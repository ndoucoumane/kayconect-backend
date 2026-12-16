package com.kayconect.authentication.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envoie les emails de compte une fois la transaction validée. Les erreurs d'envoi sont
 * journalisées sans exposer le contenu (liens à usage unique).
 */
@Component
class AccountEmailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(AccountEmailDispatcher.class);

    private final AccountEmailSender sender;

    AccountEmailDispatcher(AccountEmailSender sender) {
        this.sender = sender;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void dispatch(AccountEmail email) {
        try {
            sender.send(email);
        } catch (RuntimeException ex) {
            log.error("Failed to send {} email", email.type(), ex);
        }
    }
}
