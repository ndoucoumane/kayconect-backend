package com.kayconnect.physicalcards.application;

import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.NotificationRequest;
import com.kayconnect.notifications.NotificationService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Transmet les emails de commande aux notifications dans la transaction de l'opération : ils ne partent que
 * si elle est validée, avec reprises en cas d'échec.
 */
@Component
class OrderMailDispatcher {

    private final NotificationService notificationService;

    OrderMailDispatcher(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @EventListener
    void dispatch(OrderMail mail) {
        notificationService.enqueue(NotificationRequest.emailToUser(NotificationCategory.ORDER, mail.type(),
                mail.recipientUserId(), mail.subject(), mail.text()));
    }

    @EventListener
    void dispatch(OperationsMail mail) {
        notificationService.notifyOperations(mail.type(), mail.subject(), mail.text());
    }
}
