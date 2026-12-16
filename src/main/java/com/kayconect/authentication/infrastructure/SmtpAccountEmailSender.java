package com.kayconect.authentication.infrastructure;

import com.kayconect.authentication.application.AccountEmail;
import com.kayconect.authentication.application.AccountEmailSender;
import com.kayconect.mailing.MailMessage;
import com.kayconect.mailing.Mailer;
import org.springframework.stereotype.Component;

/**
 * Rédaction (texte brut, français) et envoi des emails de compte via le module Mailing.
 */
@Component
public class SmtpAccountEmailSender implements AccountEmailSender {

    private final Mailer mailer;

    public SmtpAccountEmailSender(Mailer mailer) {
        this.mailer = mailer;
    }

    @Override
    public void send(AccountEmail email) {
        mailer.send(new MailMessage(email.recipient(), subject(email.type()), body(email)));
    }

    static String subject(AccountEmail.Type type) {
        return switch (type) {
            case EMAIL_VERIFICATION -> "KayConect — Confirmez votre adresse email";
            case PASSWORD_RESET -> "KayConect — Réinitialisation de votre mot de passe";
            case ACCOUNT_ALREADY_EXISTS -> "KayConect — Vous avez déjà un compte";
            case PASSWORD_CHANGED -> "KayConect — Votre mot de passe a été modifié";
        };
    }

    static String body(AccountEmail email) {
        String greeting = "Bonjour " + email.firstName() + ",\n\n";
        String signature = "\n\nL'équipe KayConect\nLe contact devient connexion.";
        String content = switch (email.type()) {
            case EMAIL_VERIFICATION -> "Bienvenue sur KayConect ! Confirmez votre adresse email en ouvrant ce lien "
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
