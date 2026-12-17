package com.kayconect.physicalcards.application;

/**
 * Notification administrative destinée à la boîte d'exploitation KayConect, envoyée si la transaction
 * est validée.
 *
 * @param type code stable du message, pour le journal des notifications
 */
record OperationsMail(String type, String subject, String text) {
}
