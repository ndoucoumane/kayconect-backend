package com.elyscard.notifications.infrastructure;

import com.elyscard.notifications.domain.NotificationAttempt;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationAttemptRepository extends JpaRepository<NotificationAttempt, UUID> {

    List<NotificationAttempt> findByNotificationIdOrderByAttemptAsc(UUID notificationId);
}
