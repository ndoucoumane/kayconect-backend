package com.kayconnect.physicalcards.infrastructure;

import com.kayconnect.physicalcards.domain.CardOrder;
import com.kayconnect.physicalcards.domain.CardOrderStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CardOrderRepository extends JpaRepository<CardOrder, UUID> {

    boolean existsByReference(String reference);

    Page<CardOrder> findByUserId(UUID userId, Pageable pageable);

    Page<CardOrder> findByOrganizationId(UUID organizationId, Pageable pageable);

    /** Verrouille la commande : paiement, annulation, expiration et suivi sont sérialisés. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CardOrder o where o.id = :id")
    Optional<CardOrder> findLockedById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CardOrder o where o.reference = :reference")
    Optional<CardOrder> findLockedByReference(@Param("reference") String reference);

    @Query("""
            select o.id from CardOrder o
            where o.status = com.kayconnect.physicalcards.domain.CardOrderStatus.PENDING_PAYMENT
              and o.expiresAt <= :now
            """)
    List<UUID> findExpiredPendingIds(@Param("now") Instant now);

    @Query("""
            select o from CardOrder o
            where (:status is null or o.status = :status)
              and (:reference is null or o.reference = :reference)
            """)
    Page<CardOrder> search(@Param("status") CardOrderStatus status, @Param("reference") String reference,
            Pageable pageable);
}
