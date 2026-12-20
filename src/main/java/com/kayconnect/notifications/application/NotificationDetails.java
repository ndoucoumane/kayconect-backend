package com.kayconnect.notifications.application;

import com.kayconnect.notifications.domain.Notification;
import com.kayconnect.notifications.domain.NotificationAttempt;
import java.util.List;

/**
 * Notification et son journal de tentatives (vide pour une liste).
 */
public record NotificationDetails(Notification notification, List<NotificationAttempt> attempts) {
}
