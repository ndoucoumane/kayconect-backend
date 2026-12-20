package com.kayconnect.physicalcards.application;

import java.util.UUID;

/**
 * Email lié à une commande de cartes, envoyé à l'utilisateur désigné si la transaction est validée.
 *
 * @param type code stable du message, pour le journal des notifications
 */
record OrderMail(String type, UUID recipientUserId, String subject, String text) {
}
