package com.kayconnect.mailing;

/**
 * Port d'envoi d'email. L'appelant décide du moment de l'envoi (en pratique après validation de sa
 * transaction) et de la gestion des échecs.
 */
public interface Mailer {

    void send(MailMessage message);
}
