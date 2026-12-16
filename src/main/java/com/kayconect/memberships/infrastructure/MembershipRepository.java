package com.kayconect.memberships.infrastructure;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.memberships.MembershipStatus;
import com.kayconect.memberships.domain.Membership;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    Optional<Membership> findByOrganizationIdAndUserIdAndStatus(UUID organizationId, UUID userId, MembershipStatus status);

    boolean existsByOrganizationIdAndUserIdAndStatus(UUID organizationId, UUID userId, MembershipStatus status);

    /**
     * Recherche toujours bornée à l'organisation du contexte : un identifiant de membership
     * appartenant à une autre organisation n'est jamais trouvé.
     */
    Optional<Membership> findByIdAndOrganizationIdAndStatus(UUID id, UUID organizationId, MembershipStatus status);

    /** Membres actifs, filtrés par rôle et/ou par département ou équipe. */
    @Query("""
            select m from Membership m
            where m.organizationId = :organizationId
              and m.status = com.kayconect.memberships.MembershipStatus.ACTIVE
              and (:role is null or m.role = :role)
              and (:unitId is null or exists (
                    select 1 from MembershipUnit mu where mu.id.membershipId = m.id and mu.id.unitId = :unitId))
            """)
    Page<Membership> searchActive(@Param("organizationId") UUID organizationId, @Param("role") OrganizationRole role,
            @Param("unitId") UUID unitId, Pageable pageable);

    Page<Membership> findByUserIdAndStatus(UUID userId, MembershipStatus status, Pageable pageable);

    /**
     * Verrouille les propriétaires actifs de l'organisation : sérialise les opérations concurrentes
     * qui pourraient sinon retirer simultanément les deux derniers propriétaires.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select m from Membership m
            where m.organizationId = :organizationId
              and m.role = com.kayconect.authorization.OrganizationRole.ORGANIZATION_OWNER
              and m.status = com.kayconect.memberships.MembershipStatus.ACTIVE
            """)
    List<Membership> lockActiveOwners(@Param("organizationId") UUID organizationId);
}
