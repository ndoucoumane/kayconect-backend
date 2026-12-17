package com.kayconect.notifications.infrastructure;

import com.kayconect.mailing.MailMessage;
import com.kayconect.mailing.Mailer;
import com.kayconect.notifications.Channel;
import com.kayconect.notifications.application.NotificationChannel;
import com.kayconect.notifications.domain.Notification;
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
