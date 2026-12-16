package com.kayconect.subscriptions.infrastructure;

import com.kayconect.subscriptions.domain.Subscription;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Optional<Subscription> findByUserId(UUID userId);

    Optional<Subscription> findByOrganizationId(UUID organizationId);

    /** Échéance proche (abonnement non résilié, ou essai), non encore rappelée pour la période en cours. */
    @Query("""
            select s from Subscription s
            where (s.cancelAtPeriodEnd = false or s.trial = true)
              and s.currentPeriodEnd > :now and s.currentPeriodEnd <= :horizon
              and s.renewalRemindedAt is null
            """)
    List<Subscription> findDueForRenewalReminder(@Param("now") Instant now, @Param("horizon") Instant horizon);

    /** Droits terminés (échéance des résiliés, fin du délai de grâce des autres), fin non encore notifiée. */
    @Query("""
            select s from Subscription s
            where s.expiryNotifiedAt is null
              and ((s.cancelAtPeriodEnd = true and s.currentPeriodEnd <= :now)
                or (s.cancelAtPeriodEnd = false and s.currentPeriodEnd <= :graceLimit))
            """)
    List<Subscription> findEndedWithoutNotice(@Param("now") Instant now, @Param("graceLimit") Instant graceLimit);

    /**
     * Verrou transactionnel PostgreSQL propre au titulaire : sérialise commandes, confirmations et
     * résiliations d'un même abonnement.
     */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(hashtextextended('billing:' || cast(:subjectId as text), 0))) l",
            nativeQuery = true)
    long lockSubject(@Param("subjectId") UUID subjectId);
}
