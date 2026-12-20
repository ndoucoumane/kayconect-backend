package com.kayconnect.notifications.infrastructure;

import com.kayconnect.mailing.MailMessage;
import com.kayconnect.mailing.Mailer;
import com.kayconnect.notifications.Channel;
import com.kayconnect.notifications.application.NotificationChannel;
import com.kayconnect.notifications.domain.Notification;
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
