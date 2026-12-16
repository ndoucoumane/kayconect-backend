package com.kayconect.subscriptions.application;

import java.util.UUID;

/**
 * Email lié à l'abonnement, envoyé après validation de la transaction à l'utilisateur désigné.
 */
record BillingMail(UUID recipientUserId, String subject, String text) {
}
