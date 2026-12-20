package com.kayconnect.memberships.application;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.NotificationRequest;
import com.kayconnect.notifications.NotificationService;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Transmet les invitations aux notifications dans la transaction de l'opération. Le lien est à usage
 * unique : la notification est sensible (contenu effacé une fois délivré) ; l'administrateur peut
 * renvoyer l'invitation.
 */
@Component
class InvitationMailDispatcher {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
            .withZone(ZoneId.of("UTC"));

    private final NotificationService notificationService;

    InvitationMailDispatcher(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @EventListener
    void dispatch(InvitationMail mail) {
        notificationService.enqueue(NotificationRequest.emailTo(NotificationCategory.INVITATION, "INVITATION", mail.to(),
                "KayConnect — Invitation à rejoindre " + mail.organizationName(), body(mail)).asSensitive());
    }

    static String body(InvitationMail mail) {
        return "Bonjour,\n\n" + mail.inviterName() + " vous invite à rejoindre « " + mail.organizationName()
                + " » sur KayConnect en tant que " + roleLabel(mail.role()) + ".\n\n"
                + "Pour accepter, ouvrez ce lien (valable jusqu'au " + DATE.format(mail.expiresAt()) + ") :\n\n"
                + mail.acceptUrl() + "\n\n"
                + "Vous n'avez pas encore de compte ? Créez-le avec cette adresse email, puis ouvrez de nouveau le lien.\n"
                + "Si vous ne connaissez pas cette organisation, ignorez simplement cet email.\n\n"
                + "L'équipe KayConnect\nLe contact devient connexion.";
    }

    static String roleLabel(OrganizationRole role) {
        return switch (role) {
            case ORGANIZATION_OWNER -> "propriétaire";
            case ORGANIZATION_ADMIN -> "administrateur";
            case MANAGER -> "manager";
            case MEMBER -> "membre";
            case VIEWER -> "lecteur";
        };
    }
}
