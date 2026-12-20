package com.kayconnect.notifications.application;

import com.kayconnect.notifications.Channel;
import com.kayconnect.notifications.domain.Notification;

/**
 * Adaptateur d'un canal de livraison (email, puis WhatsApp et SMS via un prestataire). Un canal sans
 * adaptateur n'accepte aucune notification.
 */
public interface NotificationChannel {

    Channel channel();

    /**
     * Délivre la notification ; une exception signale un échec, retenté plus tard.
     */
    void deliver(Notification notification);
}
