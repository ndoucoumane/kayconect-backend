package com.kayconnect.authentication.application;

/**
 * Port d'envoi des emails de compte. Implémentation SMTP au lot 2 ; le module Notifications
 * (lot 14) la remplacera par un envoi centralisé, journalisé et avec reprises.
 */
public interface AccountEmailSender {

    void send(AccountEmail email);
}
