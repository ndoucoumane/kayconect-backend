package com.kayconect.memberships.application;

import com.kayconect.authorization.AuthorizationService;
import com.kayconect.authorization.OrganizationRole;
import com.kayconect.authorization.Permission;
import com.kayconect.authorization.TenantContext;
import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.common.exception.ConflictException;
import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.identity.UserService;
import com.kayconect.identity.UserSummary;
import com.kayconect.memberships.MembershipStatus;
import com.kayconect.memberships.domain.Membership;
import com.kayconect.memberships.infrastructure.MembershipRepository;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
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
 *   <li>gérer les membres exige {@link Permission#MEMBER_MANAGE} ;</li>
 *   <li>toute opération qui attribue ou retire le rôle propriétaire exige
 *       {@link Permission#MEMBER_MANAGE_OWNERS} (aucune escalade de privilège) ;</li>
 *   <li>une organisation conserve toujours au moins un propriétaire actif.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class MemberManagementService {

    private final MembershipRepository membershipRepository;
    private final AuthorizationService authorizationService;
    private final UserService userService;

    MemberManagementService(
            MembershipRepository membershipRepository,
            AuthorizationService authorizationService,
            UserService userService) {
        this.membershipRepository = membershipRepository;
        this.authorizationService = authorizationService;
        this.userService = userService;
    }

    public Page<MemberDetails> listMembers(UUID organizationId, OrganizationRole roleFilter, Pageable pageable) {
        authorizationService.requirePermission(organizationId, Permission.MEMBER_READ);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("joinedAt", "id"));
        Page<Membership> memberships = roleFilter == null
                ? membershipRepository.findByOrganizationIdAndStatus(organizationId, MembershipStatus.ACTIVE, sorted)
                : membershipRepository.findByOrganizationIdAndStatusAndRole(
                        organizationId, MembershipStatus.ACTIVE, roleFilter, sorted);

        Map<UUID, UserSummary> users = userService
                .findAllByIds(memberships.map(Membership::getUserId).toSet())
                .stream()
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
        return memberships.map(membership -> toDetails(membership, users.get(membership.getUserId())));
    }

    @Transactional
    public MemberDetails addMember(UUID organizationId, String email, OrganizationRole role) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.MEMBER_MANAGE);
        if (role == OrganizationRole.ORGANIZATION_OWNER) {
            authorizationService.requirePermission(context, Permission.MEMBER_MANAGE_OWNERS);
        }
        UserSummary user = userService.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Aucun utilisateur avec cette adresse email."));
        if (!user.status().canJoinOrganization()) {
            throw new BusinessRuleException("USER_NOT_ELIGIBLE", "Ce compte ne peut pas rejoindre une organisation.");
        }
        if (membershipRepository.existsByOrganizationIdAndUserIdAndStatus(organizationId, user.id(), MembershipStatus.ACTIVE)) {
            throw new ConflictException("MEMBERSHIP_ALREADY_EXISTS", "Cet utilisateur est déjà membre de l'organisation.");
        }
        Membership membership = membershipRepository.saveAndFlush(new Membership(organizationId, user.id(), role));
        return toDetails(membership, user);
    }

    @Transactional
    public MemberDetails changeRole(UUID organizationId, UUID membershipId, OrganizationRole newRole) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.MEMBER_MANAGE);
        Membership membership = findActiveMembership(organizationId, membershipId);
        if (membership.getRole() == newRole) {
            return toDetails(membership, userService.getUser(membership.getUserId()));
        }
        if (membership.isOwner() || newRole == OrganizationRole.ORGANIZATION_OWNER) {
            authorizationService.requirePermission(context, Permission.MEMBER_MANAGE_OWNERS);
        }
        if (membership.isOwner()) {
            ensureAnotherOwnerRemains(organizationId);
        }
        membership.changeRole(newRole);
        return toDetails(membershipRepository.saveAndFlush(membership), userService.getUser(membership.getUserId()));
    }

    @Transactional
    public void removeMember(UUID organizationId, UUID membershipId) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.MEMBER_MANAGE);
        Membership membership = findActiveMembership(organizationId, membershipId);
        if (membership.isOwner()) {
            authorizationService.requirePermission(context, Permission.MEMBER_MANAGE_OWNERS);
            ensureAnotherOwnerRemains(organizationId);
        }
        membership.remove();
        membershipRepository.saveAndFlush(membership);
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

    private static MemberDetails toDetails(Membership membership, UserSummary user) {
        return new MemberDetails(
                membership.getId(),
                membership.getUserId(),
                user.email(),
                user.firstName(),
                user.lastName(),
                membership.getRole(),
                membership.getJoinedAt());
    }
}
