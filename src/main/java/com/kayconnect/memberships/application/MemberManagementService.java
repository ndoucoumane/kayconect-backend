package com.kayconnect.memberships.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.authorization.Permission;
import com.kayconnect.authorization.TenantContext;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.memberships.MembershipEnded;
import com.kayconnect.memberships.MembershipStatus;
import com.kayconnect.memberships.domain.Membership;
import com.kayconnect.memberships.infrastructure.MembershipRepository;
import com.kayconnect.memberships.infrastructure.MembershipUnitRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion des membres d'une organisation, dans le contexte vérifié de l'utilisateur courant.
 *
 * <p>Règles :
 * <ul>
 *   <li>on rejoint une organisation uniquement par invitation acceptée ({@link InvitationService}) ;</li>
 *   <li>gérer les membres exige {@link Permission#MEMBER_MANAGE} ;</li>
 *   <li>toute opération qui attribue ou retire le rôle propriétaire exige
 *       {@link Permission#MEMBER_MANAGE_OWNERS} (aucune escalade de privilège) ;</li>
 *   <li>une organisation conserve toujours au moins un propriétaire actif ;</li>
 *   <li>tout départ (retrait ou départ volontaire) publie {@link MembershipEnded}.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class MemberManagementService {

    private final MembershipRepository membershipRepository;
    private final MembershipUnitRepository membershipUnitRepository;
    private final AuthorizationService authorizationService;
    private final UserService userService;
    private final UnitService unitService;
    private final ApplicationEventPublisher eventPublisher;
    private final MembershipNotifications notifications;
    private final AuditLog auditLog;

    MemberManagementService(
            MembershipRepository membershipRepository,
            MembershipUnitRepository membershipUnitRepository,
            AuthorizationService authorizationService,
            UserService userService,
            UnitService unitService,
            ApplicationEventPublisher eventPublisher,
            MembershipNotifications notifications, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.membershipRepository = membershipRepository;
        this.notifications = notifications;
        this.membershipUnitRepository = membershipUnitRepository;
        this.authorizationService = authorizationService;
        this.userService = userService;
        this.unitService = unitService;
        this.eventPublisher = eventPublisher;
    }

    public Page<MemberDetails> listMembers(UUID organizationId, OrganizationRole roleFilter, UUID unitFilter,
            Pageable pageable) {
        authorizationService.requirePermission(organizationId, Permission.MEMBER_READ);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("joinedAt", "id"));
        Page<Membership> memberships = membershipRepository.searchActive(organizationId, roleFilter, unitFilter, sorted);

        Map<UUID, UserSummary> users = userService
                .findAllByIds(memberships.map(Membership::getUserId).toSet())
                .stream()
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
        Map<UUID, List<UnitView>> units = unitService.unitsOf(memberships.map(Membership::getId).toSet());
        return memberships.map(membership ->
                toDetails(membership, users.get(membership.getUserId()), units.getOrDefault(membership.getId(), List.of())));
    }

    @Transactional
    public MemberDetails changeRole(UUID organizationId, UUID membershipId, OrganizationRole newRole) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.MEMBER_MANAGE);
        Membership membership = findActiveMembership(organizationId, membershipId);
        if (membership.getRole() != newRole) {
            if (membership.isOwner() || newRole == OrganizationRole.ORGANIZATION_OWNER) {
                authorizationService.requirePermission(context, Permission.MEMBER_MANAGE_OWNERS);
            }
            if (membership.isOwner()) {
                ensureAnotherOwnerRemains(organizationId);
            }
            OrganizationRole previousRole = membership.getRole();
            membership.changeRole(newRole);
            membershipRepository.saveAndFlush(membership);
            auditLog.record("MEMBER_ROLE_CHANGED", "MEMBERSHIP", membership.getId(), organizationId,
                    AuditLog.details("userId", membership.getUserId(), "from", previousRole, "to", newRole));
        }
        return details(membership);
    }

    @Transactional
    public void removeMember(UUID organizationId, UUID membershipId) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.MEMBER_MANAGE);
        Membership membership = findActiveMembership(organizationId, membershipId);
        if (membership.isOwner()) {
            authorizationService.requirePermission(context, Permission.MEMBER_MANAGE_OWNERS);
        }
        end(membership, false);
    }

    /** Départ volontaire de l'utilisateur courant (impossible pour le dernier propriétaire). */
    @Transactional
    public void leave(UUID organizationId) {
        TenantContext context = authorizationService.organizationContext(organizationId);
        Membership membership = membershipRepository
                .findByOrganizationIdAndUserIdAndStatus(organizationId, context.userId(), MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("MEMBERSHIP_NOT_FOUND", "Membre introuvable."));
        end(membership, true);
    }

    /**
     * @param voluntary départ du collaborateur, sinon retrait par un administrateur
     */
    private void end(Membership membership, boolean voluntary) {
        if (membership.isOwner()) {
            ensureAnotherOwnerRemains(membership.getOrganizationId());
        }
        membership.remove();
        membershipRepository.saveAndFlush(membership);
        membershipUnitRepository.deleteByMembershipId(membership.getId());
        eventPublisher.publishEvent(
                new MembershipEnded(membership.getOrganizationId(), membership.getUserId(), membership.getId()));
        notifications.memberLeft(membership, voluntary);
        auditLog.record(voluntary ? "MEMBER_LEFT" : "MEMBER_REMOVED", "MEMBERSHIP", membership.getId(),
                membership.getOrganizationId(), AuditLog.details("userId", membership.getUserId(), "role",
                        membership.getRole()));
    }

    private Membership findActiveMembership(UUID organizationId, UUID membershipId) {
        return membershipRepository
                .findByIdAndOrganizationIdAndStatus(membershipId, organizationId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("MEMBERSHIP_NOT_FOUND", "Membre introuvable."));
    }

    private void ensureAnotherOwnerRemains(UUID organizationId) {
        if (membershipRepository.lockActiveOwners(organizationId).size() <= 1) {
            throw new ConflictException("LAST_OWNER_REQUIRED",
                    "L'organisation doit conserver au moins un propriétaire actif.");
        }
    }

    private MemberDetails details(Membership membership) {
        return toDetails(membership, userService.getUser(membership.getUserId()),
                unitService.unitsOf(List.of(membership.getId())).getOrDefault(membership.getId(), List.of()));
    }

    private static MemberDetails toDetails(Membership membership, UserSummary user, List<UnitView> units) {
        return new MemberDetails(membership.getId(), membership.getUserId(), user.email(), user.firstName(),
                user.lastName(), membership.getRole(), membership.getJoinedAt(), units);
    }
}
