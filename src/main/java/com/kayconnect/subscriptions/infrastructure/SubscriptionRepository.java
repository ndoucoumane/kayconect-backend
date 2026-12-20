package com.kayconnect.subscriptions.infrastructure;

import com.kayconnect.subscriptions.domain.Subscription;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    /**
     * Abonnements (administration), par offre et statut déduit des dates : en cours, en délai de grâce
     * (échu, non résilié, avant {@code now + grâce}) ou terminé.
     *
     * @param graceStart instant avant lequel une échéance non résiliée est hors délai de grâce
     */
    @Query("""
            select s from Subscription s
            where (:planId is null or s.planId = :planId)
              and (:status is null
                   or (:status = 'ACTIVE' and s.currentPeriodEnd > :now)
                   or (:status = 'PAST_DUE' and s.currentPeriodEnd <= :now and s.cancelAtPeriodEnd = false
                       and s.currentPeriodEnd > :graceStart)
                   or (:status = 'EXPIRED' and s.currentPeriodEnd <= :now
                       and (s.cancelAtPeriodEnd = true or s.currentPeriodEnd <= :graceStart)))
            """)
    Page<Subscription> searchPlatform(@Param("planId") UUID planId, @Param("status") String status,
            @Param("now") Instant now, @Param("graceStart") Instant graceStart, Pageable pageable);
}
