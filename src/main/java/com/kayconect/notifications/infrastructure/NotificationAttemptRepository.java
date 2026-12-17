package com.kayconect.notifications.infrastructure;

import com.kayconect.notifications.domain.NotificationAttempt;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationAttemptRepository extends JpaRepository<NotificationAttempt, UUID> {

    List<NotificationAttempt> findByNotificationIdOrderByAttemptAsc(UUID notificationId);
}
