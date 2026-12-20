package com.kayconnect.notifications;

import java.util.Objects;
import java.util.UUID;

/**
 * Notification à envoyer.
 *
 * @param type             code stable du message (ex. {@code PASSWORD_RESET}), pour le journal
 * @param recipientUserId  utilisateur destinataire, ou {@code null} (adresse seule)
 * @param recipientAddress adresse sur le canal ; {@code null} : celle de l'utilisateur (email)
 * @param subject          objet (email), ou {@code null}
 * @param sensitive        contenu à effacer dès la livraison (lien à usage unique)
 */
public record NotificationRequest(Channel channel, NotificationCategory category, String type, UUID recipientUserId,
        String recipientAddress, String subject, String body, boolean sensitive) {

    public NotificationRequest {
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(body, "body");
        if (recipientUserId == null && recipientAddress == null) {
            throw new IllegalArgumentException("A recipient is required");
        }
    }

    /** Email à un utilisateur, à son adresse actuelle. */
    public static NotificationRequest emailToUser(NotificationCategory category, String type, UUID userId,
            String subject, String body) {
        return new NotificationRequest(Channel.EMAIL, category, type, Objects.requireNonNull(userId, "userId"), null,
                subject, body, false);
    }

    /** Email à une adresse (destinataire sans compte, boîte d'exploitation). */
    public static NotificationRequest emailTo(NotificationCategory category, String type, String address,
            String subject, String body) {
        return new NotificationRequest(Channel.EMAIL, category, type, null, Objects.requireNonNull(address, "address"),
                subject, body, false);
    }

    /** Même notification, au contenu effacé dès sa livraison. */
    public NotificationRequest asSensitive() {
        return new NotificationRequest(channel, category, type, recipientUserId, recipientAddress, subject, body, true);
    }
}
