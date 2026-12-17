package com.kayconect.notifications.application;

import com.kayconect.notifications.domain.Notification;
import com.kayconect.notifications.domain.NotificationAttempt;
import java.util.List;

/**
 * Notification et son journal de tentatives (vide pour une liste).
 */
public record NotificationDetails(Notification notification, List<NotificationAttempt> attempts) {
}
