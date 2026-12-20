package com.kayconnect.profiles.infrastructure;

import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.domain.ProfileStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProfileRepository extends JpaRepository<ProfessionalProfile, UUID> {

    Optional<ProfessionalProfile> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    Optional<ProfessionalProfile> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Page<ProfessionalProfile> findByOwnerUserId(UUID ownerUserId, Pageable pageable);

    Page<ProfessionalProfile> findByOwnerUserIdAndStatus(UUID ownerUserId, ProfileStatus status, Pageable pageable);

    Page<ProfessionalProfile> findByOrganizationId(UUID organizationId, Pageable pageable);

    long countByOwnerUserId(UUID ownerUserId);

    long countByOrganizationIdAndOwnerUserIdIsNull(UUID organizationId);

    List<ProfessionalProfile> findByOwnerUserIdAndOrganizationId(UUID ownerUserId, UUID organizationId);

    boolean existsBySlug(String slug);

    /**
     * Verrou transactionnel PostgreSQL propre à l'utilisateur ou à l'organisation : sérialise les
     * créations de profils concurrentes pour que le quota ne puisse pas être dépassé.
     */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(hashtextextended(cast(:ownerId as text), 0))) l",
            nativeQuery = true)
    long lockOwnerForCreation(@Param("ownerId") UUID ownerId);
}
