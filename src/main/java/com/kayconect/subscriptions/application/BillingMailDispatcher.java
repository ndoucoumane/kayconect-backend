package com.kayconect.subscriptions.application;

import com.kayconect.identity.UserService;
import com.kayconect.mailing.MailMessage;
import com.kayconect.mailing.Mailer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envoie les emails d'abonnement après validation de la transaction ; un échec est journalisé sans
 * annuler l'opération (les informations restent consultables dans l'application).
 */
@Component
class BillingMailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(BillingMailDispatcher.class);

    private final Mailer mailer;
    private final UserService userService;

    BillingMailDispatcher(Mailer mailer, UserService userService) {
        this.mailer = mailer;
        this.userService = userService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void dispatch(BillingMail mail) {
        try {
            userService.findUser(mail.recipientUserId())
                    .ifPresent(user -> mailer.send(new MailMessage(user.email(), mail.subject(), mail.text())));
        } catch (RuntimeException ex) {
            log.error("Failed to send billing email", ex);
        }
    }
}
