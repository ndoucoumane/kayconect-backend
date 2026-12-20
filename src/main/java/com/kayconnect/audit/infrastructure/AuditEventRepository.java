package com.kayconnect.audit.infrastructure;

import com.kayconnect.audit.domain.AuditEvent;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    /** Sérialise les écritures du journal jusqu'à la fin de la transaction. */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(hashtextextended('audit-chain', 0))) l",
            nativeQuery = true)
    long lockChain();

    @Query(value = "select hash from audit_events order by sequence desc limit 1", nativeQuery = true)
    Optional<String> findLastHash();

    /** Lot d'entrées dans l'ordre de la chaîne, après {@code afterSequence}. */
    @Query("select e from AuditEvent e where e.sequence > :after order by e.sequence")
    List<AuditEvent> findChainAfter(@Param("after") long afterSequence, Pageable pageable);

    @Query("""
            select e from AuditEvent e
            where (:actorId is null or e.actorId = :actorId)
              and (:action is null or e.action = :action)
              and (:targetType is null or e.targetType = :targetType)
              and (:targetId is null or e.targetId = :targetId)
              and (:organizationId is null or e.organizationId = :organizationId)
              and e.occurredAt >= :from and e.occurredAt < :to
            """)
    Page<AuditEvent> search(@Param("actorId") UUID actorId, @Param("action") String action,
            @Param("targetType") String targetType, @Param("targetId") String targetId,
            @Param("organizationId") UUID organizationId, @Param("from") Instant from, @Param("to") Instant to,
            Pageable pageable);
}
