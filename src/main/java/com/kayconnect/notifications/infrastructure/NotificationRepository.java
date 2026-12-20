package com.kayconnect.notifications.infrastructure;

import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.domain.Notification;
import com.kayconnect.notifications.domain.NotificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    /**
     * Verrouille la notification si elle est à délivrer ; une notification déjà prise par une autre
     * instance est ignorée ({@code SKIP LOCKED}) : jamais deux livraisons simultanées.
     */
    @Query(value = """
            select * from notifications
            where id = :id and status = 'PENDING' and next_attempt_at <= :now
            for update skip locked
            """, nativeQuery = true)
    Optional<Notification> lockIfDue(@Param("id") UUID id, @Param("now") Instant now);

    @Query("""
            select n.id from Notification n
            where n.status = com.kayconnect.notifications.domain.NotificationStatus.PENDING and n.nextAttemptAt <= :now
            order by n.nextAttemptAt
            """)
    List<UUID> findDueIds(@Param("now") Instant now, Pageable pageable);

    @Query("""
            select n from Notification n
            where (:status is null or n.status = :status)
              and (:category is null or n.category = :category)
              and (:recipient is null or lower(n.recipientAddress) = :recipient)
            """)
    Page<Notification> search(@Param("status") NotificationStatus status,
            @Param("category") NotificationCategory category, @Param("recipient") String recipient, Pageable pageable);

    @Modifying
    @Query("""
            update Notification n set n.body = null, n.contentErasedAt = :now
            where n.body is not null and n.status <> com.kayconnect.notifications.domain.NotificationStatus.PENDING
              and n.createdAt < :before
            """)
    int eraseContentCreatedBefore(@Param("before") Instant before, @Param("now") Instant now);
}
