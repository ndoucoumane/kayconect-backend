package com.kayconnect.authentication.application;

/**
 * Email transactionnel lié au compte. Publié comme événement dans la transaction de l'opération et
 * envoyé, avec reprises, seulement si elle est validée.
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
