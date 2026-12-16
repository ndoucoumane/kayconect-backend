package com.kayconect.physicalcards.application;

import com.kayconect.identity.UserService;
import com.kayconect.mailing.MailMessage;
import com.kayconect.mailing.Mailer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envoie les emails de commande après validation de la transaction ; un échec est journalisé sans
 * annuler l'opération (le suivi reste consultable dans l'application).
 */
@Component
class OrderMailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OrderMailDispatcher.class);

    private final Mailer mailer;
    private final UserService userService;

    OrderMailDispatcher(Mailer mailer, UserService userService) {
        this.mailer = mailer;
        this.userService = userService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void dispatch(OrderMail mail) {
        try {
            userService.findUser(mail.recipientUserId())
                    .ifPresent(user -> mailer.send(new MailMessage(user.email(), mail.subject(), mail.text())));
        } catch (RuntimeException ex) {
            log.error("Failed to send card order email", ex);
        }
    }
}
