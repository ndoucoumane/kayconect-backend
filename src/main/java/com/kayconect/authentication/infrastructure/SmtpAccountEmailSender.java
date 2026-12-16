package com.kayconect.authentication.infrastructure;

import com.kayconect.authentication.application.AccountEmail;
import com.kayconect.authentication.application.AccountEmailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Envoi SMTP minimal (texte brut, français) des emails de compte.
 */
@Component
public class SmtpAccountEmailSender implements AccountEmailSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpAccountEmailSender(JavaMailSender mailSender, @Value("${kayconect.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(AccountEmail email) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email.recipient());
        message.setSubject(subject(email.type()));
        message.setText(body(email));
        mailSender.send(message);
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
