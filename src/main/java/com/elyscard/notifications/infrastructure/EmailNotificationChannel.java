package com.elyscard.notifications.infrastructure;

import com.elyscard.mailing.MailMessage;
import com.elyscard.mailing.Mailer;
import com.elyscard.notifications.Channel;
import com.elyscard.notifications.application.NotificationChannel;
import com.elyscard.notifications.domain.Notification;
import org.springframework.stereotype.Component;

/**
 * Canal email, par le module Mailing (SMTP).
 */
@Component
class EmailNotificationChannel implements NotificationChannel {

    private final Mailer mailer;

    EmailNotificationChannel(Mailer mailer) {
        this.mailer = mailer;
    }

    @Override
    public Channel channel() {
        return Channel.EMAIL;
    }

    @Override
    public void deliver(Notification notification) {
        mailer.send(new MailMessage(notification.getRecipientAddress(), notification.getSubject(),
                notification.getBody()));
    }
}
