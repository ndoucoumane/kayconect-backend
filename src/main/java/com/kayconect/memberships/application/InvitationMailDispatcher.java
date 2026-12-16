package com.kayconect.memberships.application;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.mailing.MailMessage;
import com.kayconect.mailing.Mailer;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envoie les invitations après validation de la transaction. Un échec d'envoi est journalisé sans
 * le lien (à usage unique) ; l'administrateur peut renvoyer l'invitation.
 */
@Component
class InvitationMailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(InvitationMailDispatcher.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
            .withZone(ZoneId.of("UTC"));

    private final Mailer mailer;

    InvitationMailDispatcher(Mailer mailer) {
        this.mailer = mailer;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void dispatch(InvitationMail mail) {
        try {
            mailer.send(new MailMessage(mail.to(), "KayConect — Invitation à rejoindre " + mail.organizationName(), body(mail)));
        } catch (RuntimeException ex) {
            log.error("Failed to send invitation email", ex);
        }
    }

    static String body(InvitationMail mail) {
        return "Bonjour,\n\n" + mail.inviterName() + " vous invite à rejoindre « " + mail.organizationName()
                + " » sur KayConect en tant que " + roleLabel(mail.role()) + ".\n\n"
                + "Pour accepter, ouvrez ce lien (valable jusqu'au " + DATE.format(mail.expiresAt()) + ") :\n\n"
                + mail.acceptUrl() + "\n\n"
                + "Vous n'avez pas encore de compte ? Créez-le avec cette adresse email, puis ouvrez de nouveau le lien.\n"
                + "Si vous ne connaissez pas cette organisation, ignorez simplement cet email.\n\n"
                + "L'équipe KayConect\nLe contact devient connexion.";
    }

    private static String roleLabel(OrganizationRole role) {
        return switch (role) {
            case ORGANIZATION_OWNER -> "propriétaire";
            case ORGANIZATION_ADMIN -> "administrateur";
            case MANAGER -> "manager";
            case MEMBER -> "membre";
            case VIEWER -> "lecteur";
        };
    }
}
