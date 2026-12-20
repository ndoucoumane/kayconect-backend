package com.kayconnect.notifications.infrastructure;

import com.kayconnect.notifications.domain.NotificationAttempt;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationAttemptRepository extends JpaRepository<NotificationAttempt, UUID> {

    List<NotificationAttempt> findByNotificationIdOrderByAttemptAsc(UUID notificationId);
}
