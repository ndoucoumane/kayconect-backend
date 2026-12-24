package com.elyscard.physicalcards.infrastructure;

import com.elyscard.physicalcards.domain.IncludedCardGrant;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IncludedCardGrantRepository extends JpaRepository<IncludedCardGrant, UUID> {

    boolean existsByPaymentId(UUID paymentId);

    List<IncludedCardGrant> findByUserIdAndOrderIdIsNullOrderByCreatedAtAsc(UUID userId);

    List<IncludedCardGrant> findByOrganizationIdAndOrderIdIsNullOrderByCreatedAtAsc(UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from IncludedCardGrant g where g.id = :id")
    Optional<IncludedCardGrant> findLockedById(@Param("id") UUID id);
}
