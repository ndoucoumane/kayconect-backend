package com.kayconnect.memberships.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.authorization.Permission;
import com.kayconnect.authorization.TenantContext;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.security.SecureTokens;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.memberships.MembershipStatus;
import com.kayconnect.memberships.OrganizationNameProvider;
import com.kayconnect.memberships.SeatPolicy;
import com.kayconnect.memberships.domain.Invitation;
import com.kayconnect.memberships.domain.InvitationStatus;
import com.kayconnect.memberships.domain.Membership;
import com.kayconnect.memberships.infrastructure.InvitationRepository;
import com.kayconnect.memberships.infrastructure.MembershipRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Invitations : seul moyen de rejoindre une organisation (consentement du collaborateur).
 *
 * <p>Règles : inviter exige {@link Permission#INVITATION_MANAGE}, et inviter un propriétaire
 * {@link Permission#MEMBER_MANAGE_OWNERS} ; une seule invitation en attente par adresse ;
 * membres actifs et invitations en attente ne dépassent pas les sièges de l'offre ({@link SeatPolicy}) ;
 * l'acceptation exige un compte actif (email vérifié) dont l'adresse est celle de l'invitation.
 * Pour toute autre personne, l'invitation est introuvable.
 */
@Service
@Transactional(readOnly = true)
public class InvitationService {

    private final InvitationRepository invitationRepository;
    private final MembershipRepository membershipRepository;
    private final AuthorizationService authorizationService;
    private final UserService userService;
    private final OrganizationNameProvider organizationNames;
    private final SeatPolicy seatPolicy;
    private final ApplicationEventPublisher eventPublisher;
    private final InvitationProperties properties;
    private final Clock clock;
    private final String frontendBaseUrl;
    private final MembershipNotifications notifications;

    InvitationService(
            InvitationRepository invitationRepository,
            MembershipRepository membershipRepository,
            AuthorizationService authorizationService,
            UserService userService,
            OrganizationNameProvider organizationNames,
            SeatPolicy seatPolicy,
            ApplicationEventPublisher eventPublisher,
            InvitationProperties properties,
            Clock clock,
            @Value("${kayconnect.frontend.base-url}") String frontendBaseUrl,
            MembershipNotifications notifications) {
        this.invitationRepository = invitationRepository;
        this.notifications = notifications;
        this.membershipRepository = membershipRepository;
        this.authorizationService = authorizationService;
        this.userService = userService;
        this.organizationNames = organizationNames;
        this.seatPolicy = seatPolicy;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    @Transactional
    public InvitationView invite(UUID organizationId, String email, OrganizationRole role) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.INVITATION_MANAGE);
        if (role == OrganizationRole.ORGANIZATION_OWNER) {
            authorizationService.requirePermission(context, Permission.MEMBER_MANAGE_OWNERS);
        }
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        userService.findByEmail(normalizedEmail)
                .filter(user -> membershipRepository.existsByOrganizationIdAndUserIdAndStatus(
                        organizationId, user.id(), MembershipStatus.ACTIVE))
                .ifPresent(user -> {
                    throw new ConflictException("ALREADY_MEMBER", "Cette personne est déjà membre de l'organisation.");
                });

        Instant now = now();
        invitationRepository.findByOrganizationIdAndEmailAndStatus(organizationId, normalizedEmail, InvitationStatus.PENDING)
                .ifPresent(existing -> {
                    if (existing.statusAt(now) == InvitationStatus.PENDING) {
                        throw new ConflictException("INVITATION_ALREADY_PENDING",
                                "Une invitation est déjà en attente pour cette adresse : renvoyez-la si nécessaire.");
                    }
                    existing.revoke(now);
                    invitationRepository.saveAndFlush(existing);
                });
        requireFreeSeat(organizationId, now);

        String token = SecureTokens.generate();
        Invitation invitation = invitationRepository.saveAndFlush(new Invitation(organizationId, normalizedEmail, role,
                SecureTokens.hash(token), now.plus(properties.ttl()), context.userId(), now));
        sendMail(invitation, token, context.userId());
        return views(List.of(invitation), null).get(0);
    }

    public Page<InvitationView> list(UUID organizationId, InvitationStatus status, Pageable pageable) {
        authorizationService.requirePermission(organizationId, Permission.INVITATION_MANAGE);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt"));
        InvitationStatus stored = status == InvitationStatus.EXPIRED ? InvitationStatus.PENDING : status;
        Page<Invitation> invitations = invitationRepository.search(organizationId, stored, sorted);
        List<InvitationView> views = views(invitations.getContent(), null);
        return new PageImpl<>(views, sorted, invitations.getTotalElements());
    }

    /** Nouveau lien (l'ancien devient invalide) et nouvelle échéance ; limité à un envoi par minute. */
    @Transactional
    public InvitationView resend(UUID organizationId, UUID invitationId) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.INVITATION_MANAGE);
        Invitation invitation = findInOrganization(organizationId, invitationId);
        Instant now = now();
        if (invitation.getLastSentAt().plus(properties.resendCooldown()).isAfter(now)) {
            throw new BusinessRuleException("INVITATION_RECENTLY_SENT", "Cette invitation vient d'être envoyée.");
        }
        if (invitation.statusAt(now) == InvitationStatus.EXPIRED) {
            requireFreeSeat(organizationId, now);
        }
        String token = SecureTokens.generate();
        invitation.renew(SecureTokens.hash(token), now.plus(properties.ttl()), now);
        invitationRepository.saveAndFlush(invitation);
        sendMail(invitation, token, context.userId());
        return views(List.of(invitation), null).get(0);
    }

    @Transactional
    public InvitationView revoke(UUID organizationId, UUID invitationId) {
        authorizationService.requirePermission(organizationId, Permission.INVITATION_MANAGE);
        Invitation invitation = findInOrganization(organizationId, invitationId);
        invitation.revoke(now());
        return views(List.of(invitationRepository.saveAndFlush(invitation)), null).get(0);
    }

    /** Invitations en attente adressées à l'utilisateur courant. */
    public List<InvitationView> myInvitations() {
        UserSummary user = currentUser();
        return views(invitationRepository.findByEmailAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                user.email(), InvitationStatus.PENDING, now()), user);
    }

    /** Résout le lien reçu par email ; introuvable s'il n'est pas destiné à l'utilisateur courant. */
    public InvitationView resolve(String token) {
        UserSummary user = currentUser();
        Invitation invitation = invitationRepository.findByTokenHash(SecureTokens.hash(token))
                .filter(candidate -> candidate.getEmail().equals(user.email()))
                .orElseThrow(InvitationService::notFound);
        return views(List.of(invitation), user).get(0);
    }

    @Transactional
    public InvitationView accept(UUID invitationId) {
        UserSummary user = currentUser();
        Invitation invitation = addressedTo(invitationId, user);
        Instant now = now();
        if (invitation.statusAt(now) == InvitationStatus.PENDING
                && membershipRepository.existsByOrganizationIdAndUserIdAndStatus(
                        invitation.getOrganizationId(), user.id(), MembershipStatus.ACTIVE)) {
            throw new ConflictException("MEMBERSHIP_ALREADY_EXISTS", "Vous êtes déjà membre de cette organisation.");
        }
        if (invitation.statusAt(now) == InvitationStatus.PENDING) {
            membershipRepository.lockSeats(invitation.getOrganizationId());
            if (membershipRepository.countByOrganizationIdAndStatus(invitation.getOrganizationId(), MembershipStatus.ACTIVE)
                    >= seatPolicy.maxSeats(invitation.getOrganizationId())) {
                throw seatLimitReached();
            }
        }
        invitation.accept(user.id(), now);
        membershipRepository.saveAndFlush(new Membership(invitation.getOrganizationId(), user.id(), invitation.getRole()));
        notifications.invitationAccepted(invitation, user);
        return views(List.of(invitationRepository.saveAndFlush(invitation)), user).get(0);
    }

    @Transactional
    public InvitationView decline(UUID invitationId) {
        UserSummary user = currentUser();
        Invitation invitation = addressedTo(invitationId, user);
        invitation.decline(now());
        notifications.invitationDeclined(invitation);
        return views(List.of(invitationRepository.saveAndFlush(invitation)), user).get(0);
    }

    private Invitation addressedTo(UUID invitationId, UserSummary user) {
        return invitationRepository.findById(invitationId)
                .filter(invitation -> invitation.getEmail().equals(user.email()))
                .orElseThrow(InvitationService::notFound);
    }

    private Invitation findInOrganization(UUID organizationId, UUID invitationId) {
        return invitationRepository.findByIdAndOrganizationId(invitationId, organizationId)
                .orElseThrow(InvitationService::notFound);
    }

    /** Un siège libre : membres actifs et invitations en attente (non expirées) sous la limite de l'offre. */
    private void requireFreeSeat(UUID organizationId, Instant now) {
        membershipRepository.lockSeats(organizationId);
        long used = membershipRepository.countByOrganizationIdAndStatus(organizationId, MembershipStatus.ACTIVE)
                + invitationRepository.countByOrganizationIdAndStatusAndExpiresAtAfter(organizationId, InvitationStatus.PENDING, now);
        if (used >= seatPolicy.maxSeats(organizationId)) {
            throw seatLimitReached();
        }
    }

    private static BusinessRuleException seatLimitReached() {
        return new BusinessRuleException("SEAT_LIMIT_REACHED",
                "L'organisation a atteint le nombre de sièges de son offre : passez à une offre supérieure.");
    }

    /** L'acceptation exige un compte actif, donc une adresse email vérifiée. */
    private UserSummary currentUser() {
        return userService.getUser(authorizationService.personalContext().userId());
    }

    private void sendMail(Invitation invitation, String token, UUID inviterId) {
        UserSummary inviter = userService.getUser(inviterId);
        eventPublisher.publishEvent(new InvitationMail(invitation.getEmail(),
                organizationNames.nameOf(invitation.getOrganizationId()),
                inviter.firstName() + " " + inviter.lastName(),
                invitation.getRole(),
                frontendBaseUrl + "/invitations/accept?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8),
                invitation.getExpiresAt()));
    }

    /** Vues d'invitations : inviteurs et noms d'organisations chargés en deux requêtes au total. */
    private List<InvitationView> views(List<Invitation> invitations, UserSummary currentUser) {
        Map<UUID, UserSummary> inviters = userService.findAllByIds(
                        invitations.stream().map(Invitation::getInvitedBy).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(UserSummary::id, Function.identity()));
        Map<UUID, String> organizations = invitations.isEmpty()
                ? Map.of()
                : organizationNames.namesOf(invitations.stream().map(Invitation::getOrganizationId).collect(Collectors.toSet()));
        Instant now = now();
        return invitations.stream().map(invitation -> {
            UserSummary inviter = inviters.get(invitation.getInvitedBy());
            return new InvitationView(invitation.getId(), invitation.getOrganizationId(),
                    organizations.get(invitation.getOrganizationId()), invitation.getEmail(), invitation.getRole(),
                    invitation.statusAt(now), invitation.getExpiresAt(), inviter.firstName() + " " + inviter.lastName(),
                    invitation.getCreatedAt(), invitation.getRespondedAt(),
                    currentUser != null && currentUser.email().equals(invitation.getEmail()));
        }).toList();
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("INVITATION_NOT_FOUND", "Invitation introuvable.");
    }
}
