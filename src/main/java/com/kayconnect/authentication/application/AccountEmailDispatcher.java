package com.kayconnect.authentication.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Transmet les emails de compte dans la transaction de l'opération : ils ne sont envoyés que si elle
 * est validée, puis retentés en cas d'échec (module Notifications).
 */
@Component
class AccountEmailDispatcher {

    private final AccountEmailSender sender;

    AccountEmailDispatcher(AccountEmailSender sender) {
        this.sender = sender;
    }

    @EventListener
    void dispatch(AccountEmail email) {
        sender.send(email);
    }
}
