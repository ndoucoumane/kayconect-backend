package com.kayconnect.memberships.infrastructure;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.memberships.MembershipStatus;
import com.kayconnect.memberships.domain.Membership;
import jakarta.persistence.LockModeType;
import java.util.Collection;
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
    List<Membership> findByOrganizationIdAndStatusAndRoleIn(UUID organizationId, MembershipStatus status,
            Collection<OrganizationRole> roles);

    Optional<Membership> findByIdAndOrganizationIdAndStatus(UUID id, UUID organizationId, MembershipStatus status);

    /** Membres actifs, filtrés par rôle et/ou par département ou équipe. */
    @Query("""
            select m from Membership m
            where m.organizationId = :organizationId
              and m.status = com.kayconnect.memberships.MembershipStatus.ACTIVE
              and (:role is null or m.role = :role)
              and (:unitId is null or exists (
                    select 1 from MembershipUnit mu where mu.id.membershipId = m.id and mu.id.unitId = :unitId))
            """)
    Page<Membership> searchActive(@Param("organizationId") UUID organizationId, @Param("role") OrganizationRole role,
            @Param("unitId") UUID unitId, Pageable pageable);

    Page<Membership> findByUserIdAndStatus(UUID userId, MembershipStatus status, Pageable pageable);

    long countByOrganizationIdAndStatus(UUID organizationId, MembershipStatus status);

    /**
     * Verrou transactionnel PostgreSQL propre aux sièges de l'organisation : sérialise invitations et
     * acceptations pour que la limite de l'offre ne puisse pas être dépassée.
     */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(hashtextextended('seats:' || cast(:organizationId as text), 0))) l",
            nativeQuery = true)
    long lockSeats(@Param("organizationId") UUID organizationId);

    /**
     * Verrouille les propriétaires actifs de l'organisation : sérialise les opérations concurrentes
     * qui pourraient sinon retirer simultanément les deux derniers propriétaires.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select m from Membership m
            where m.organizationId = :organizationId
              and m.role = com.kayconnect.authorization.OrganizationRole.ORGANIZATION_OWNER
              and m.status = com.kayconnect.memberships.MembershipStatus.ACTIVE
            """)
    List<Membership> lockActiveOwners(@Param("organizationId") UUID organizationId);
}
