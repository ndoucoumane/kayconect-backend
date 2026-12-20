package com.kayconnect.memberships.infrastructure;

import com.kayconnect.memberships.domain.Invitation;
import com.kayconnect.memberships.domain.InvitationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {

    Optional<Invitation> findByTokenHash(String tokenHash);

    Optional<Invitation> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<Invitation> findByOrganizationIdAndEmailAndStatus(UUID organizationId, String email, InvitationStatus status);

    @Query("""
            select i from Invitation i
            where i.organizationId = :organizationId
              and (:status is null or i.status = :status)
            """)
    Page<Invitation> search(@Param("organizationId") UUID organizationId, @Param("status") InvitationStatus status,
            Pageable pageable);

    long countByOrganizationIdAndStatusAndExpiresAtAfter(UUID organizationId, InvitationStatus status, Instant now);

    List<Invitation> findByEmailAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
            String email, InvitationStatus status, Instant now);
}
