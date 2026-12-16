package com.kayconect.physicalcards.application;

import java.util.UUID;

/**
 * Email lié à une commande de cartes, envoyé après validation de la transaction à l'utilisateur désigné.
 */
record OrderMail(UUID recipientUserId, String subject, String text) {
}
