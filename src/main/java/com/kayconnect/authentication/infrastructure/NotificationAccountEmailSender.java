package com.kayconnect.authentication.infrastructure;

import com.kayconnect.authentication.application.AccountEmail;
import com.kayconnect.authentication.application.AccountEmailSender;
import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.NotificationRequest;
import com.kayconnect.notifications.NotificationService;
import org.springframework.stereotype.Component;

/**
 * Rédaction (texte brut, français) des emails de compte, envoyés par le module Notifications. Les liens à
 * usage unique (vérification, réinitialisation) rendent la notification sensible : son contenu est effacé
 * dès qu'elle est délivrée.
 */
@Component
public class NotificationAccountEmailSender implements AccountEmailSender {

    private final NotificationService notificationService;

    public NotificationAccountEmailSender(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Override
    public void send(AccountEmail email) {
        NotificationRequest request = NotificationRequest.emailTo(NotificationCategory.ACCOUNT, email.type().name(),
                email.recipient(), subject(email.type()), body(email));
        notificationService.enqueue(switch (email.type()) {
            case EMAIL_VERIFICATION, PASSWORD_RESET -> request.asSensitive();
            case ACCOUNT_ALREADY_EXISTS, PASSWORD_CHANGED -> request;
        });
    }

    public static String subject(AccountEmail.Type type) {
        return switch (type) {
            case EMAIL_VERIFICATION -> "KayConnect — Confirmez votre adresse email";
            case PASSWORD_RESET -> "KayConnect — Réinitialisation de votre mot de passe";
            case ACCOUNT_ALREADY_EXISTS -> "KayConnect — Vous avez déjà un compte";
            case PASSWORD_CHANGED -> "KayConnect — Votre mot de passe a été modifié";
        };
    }

    public static String body(AccountEmail email) {
        String greeting = "Bonjour " + email.firstName() + ",\n\n";
        String signature = "\n\nL'équipe KayConnect\nLe contact devient connexion.";
        String content = switch (email.type()) {
            case EMAIL_VERIFICATION -> "Bienvenue sur KayConnect ! Confirmez votre adresse email en ouvrant ce lien "
                    + "(valable 24 heures) :\n\n" + email.actionUrl();
            case PASSWORD_RESET -> "Vous avez demandé la réinitialisation de votre mot de passe. Ouvrez ce lien "
                    + "(valable 1 heure) :\n\n" + email.actionUrl()
                    + "\n\nSi vous n'êtes pas à l'origine de cette demande, ignorez cet email.";
            case ACCOUNT_ALREADY_EXISTS -> "Une inscription a été tentée avec votre adresse email, mais vous avez "
                    + "déjà un compte. Connectez-vous ici :\n\n" + email.actionUrl()
                    + "\n\nMot de passe oublié ? Utilisez « Mot de passe oublié » sur la page de connexion.";
            case PASSWORD_CHANGED -> "Le mot de passe de votre compte vient d'être modifié et vos autres sessions "
                    + "ont été déconnectées.\n\nSi vous n'êtes pas à l'origine de ce changement, réinitialisez "
                    + "immédiatement votre mot de passe :\n\n" + email.actionUrl();
        };
        return greeting + content + signature;
    }
}
