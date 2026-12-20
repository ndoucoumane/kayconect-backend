package com.kayconnect.notifications.application;

import java.util.UUID;

/**
 * Notification enregistrée : sa première livraison est tentée après validation de la transaction.
 */
public record NotificationQueued(UUID notificationId) {
}
