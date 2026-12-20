package com.kayconnect.memberships;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.authorization.OrganizationRoleProvider;
import com.kayconnect.memberships.domain.InvitationStatus;
import com.kayconnect.memberships.domain.Membership;
import com.kayconnect.memberships.infrastructure.InvitationRepository;
import com.kayconnect.memberships.infrastructure.MembershipRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Memberships pour les autres modules. Ces opérations ne contrôlent pas
 * les droits : elles sont appelées par des services qui ont déjà vérifié le contexte.
 */
@Service
@Transactional(readOnly = true)
public class MembershipService implements OrganizationRoleProvider {

    private final MembershipRepository membershipRepository;
    private final InvitationRepository invitationRepository;
    private final Clock clock;

    MembershipService(MembershipRepository membershipRepository, InvitationRepository invitationRepository, Clock clock) {
        this.membershipRepository = membershipRepository;
        this.invitationRepository = invitationRepository;
        this.clock = clock;
    }

    /**
     * Enregistre le créateur d'une organisation comme propriétaire. Doit s'exécuter dans la
     * transaction de création de l'organisation.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public MembershipView createOwnerMembership(UUID organizationId, UUID userId) {
        Membership membership = new Membership(organizationId, userId, OrganizationRole.ORGANIZATION_OWNER);
        return membershipRepository.save(membership).toView();
    }

    /** Sièges occupés : membres actifs et invitations en attente non expirées. */
    public long countUsedSeats(UUID organizationId) {
        return membershipRepository.countByOrganizationIdAndStatus(organizationId, MembershipStatus.ACTIVE)
                + invitationRepository.countByOrganizationIdAndStatusAndExpiresAtAfter(
                        organizationId, InvitationStatus.PENDING, clock.instant());
    }

    /** L'utilisateur est-il membre actif de l'organisation ? */
    public boolean isActiveMember(UUID organizationId, UUID userId) {
        return membershipRepository.existsByOrganizationIdAndUserIdAndStatus(organizationId, userId, MembershipStatus.ACTIVE);
    }

    /** Membre actif désigné par son appartenance, dans l'organisation donnée. */
    public Optional<MembershipView> findActiveMembership(UUID organizationId, UUID membershipId) {
        return membershipRepository.findByIdAndOrganizationIdAndStatus(membershipId, organizationId, MembershipStatus.ACTIVE)
                .map(Membership::toView);
    }

    @Override
    public Optional<OrganizationRole> findActiveRole(UUID organizationId, UUID userId) {
        return membershipRepository
                .findByOrganizationIdAndUserIdAndStatus(organizationId, userId, MembershipStatus.ACTIVE)
                .map(Membership::getRole);
    }

    /**
     * Appartenances actives d'un utilisateur, de la plus ancienne à la plus récente.
     */
    public Page<MembershipView> findActiveMembershipsOfUser(UUID userId, Pageable pageable) {
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("joinedAt", "id"));
        return membershipRepository.findByUserIdAndStatus(userId, MembershipStatus.ACTIVE, sorted)
                .map(Membership::toView);
    }
}
