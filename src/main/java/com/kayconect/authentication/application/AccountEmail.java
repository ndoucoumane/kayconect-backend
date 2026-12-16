package com.kayconect.authentication.application;

/**
 * Email transactionnel lié au compte. Publié comme événement et envoyé après validation de la
 * transaction : un échec d'envoi n'annule jamais l'opération métier.
 *
 * @param actionUrl lien d'action (vérification, réinitialisation, connexion), ou {@code null}
 */
public record AccountEmail(Type type, String recipient, String firstName, String actionUrl) {

    public enum Type {
        EMAIL_VERIFICATION,
        PASSWORD_RESET,
        ACCOUNT_ALREADY_EXISTS,
        PASSWORD_CHANGED
    }
}
