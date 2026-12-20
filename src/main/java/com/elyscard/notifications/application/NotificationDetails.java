package com.elyscard.notifications.application;

import com.elyscard.notifications.domain.Notification;
import com.elyscard.notifications.domain.NotificationAttempt;
import java.util.List;

/**
 * Notification et son journal de tentatives (vide pour une liste).
 */
public record NotificationDetails(Notification notification, List<NotificationAttempt> attempts) {
}
