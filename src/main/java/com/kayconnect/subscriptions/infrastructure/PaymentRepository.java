package com.kayconnect.subscriptions.infrastructure;

import com.kayconnect.subscriptions.domain.Payment;
import com.kayconnect.subscriptions.domain.PaymentStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    boolean existsByReference(String reference);

    Optional<Payment> findByReference(String reference);

    Optional<Payment> findByUserIdAndStatus(UUID userId, PaymentStatus status);

    Optional<Payment> findByOrganizationIdAndStatus(UUID organizationId, PaymentStatus status);

    Page<Payment> findByUserId(UUID userId, Pageable pageable);

    Page<Payment> findByOrganizationId(UUID organizationId, Pageable pageable);

    @Query("""
            select p from Payment p
            where (:status is null or p.status = :status)
              and (:reference is null or p.reference = :reference)
            """)
    Page<Payment> search(@Param("status") PaymentStatus status, @Param("reference") String reference, Pageable pageable);
}
