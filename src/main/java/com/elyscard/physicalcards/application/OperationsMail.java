package com.elyscard.physicalcards.application;

/**
 * Notification administrative destinée à la boîte d'exploitation ElysCard, envoyée si la transaction
 * est validée.
 *
 * @param type code stable du message, pour le journal des notifications
 */
record OperationsMail(String type, String subject, String text) {
}
