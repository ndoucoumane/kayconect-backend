package com.kayconnect.subscriptions.application;

import java.util.UUID;

/**
 * Email lié à l'abonnement, envoyé à l'utilisateur désigné si la transaction est validée.
 *
 * @param type code stable du message, pour le journal des notifications
 */
record BillingMail(String type, UUID recipientUserId, String subject, String text) {
}
