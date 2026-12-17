package com.kayconect.cards.application;

import com.kayconect.cards.domain.DigitalCard;
import com.kayconect.notifications.NotificationCategory;
import com.kayconect.notifications.NotificationRequest;
import com.kayconect.notifications.NotificationService;
import com.kayconect.organizations.OrganizationBranding;
import com.kayconect.organizations.OrganizationDirectory;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Prévient un collaborateur qu'une carte d'entreprise lui est attribuée (sauf s'il se l'attribue
 * lui-même). Enregistrée dans la transaction de l'attribution.
 */
@Component
class CardAssignmentNotifications {

    private final NotificationService notificationService;
    private final OrganizationDirectory organizationDirectory;
    private final String frontendBaseUrl;

    CardAssignmentNotifications(NotificationService notificationService, OrganizationDirectory organizationDirectory,
            @Value("${kayconect.frontend.base-url}") String frontendBaseUrl) {
        this.notificationService = notificationService;
        this.organizationDirectory = organizationDirectory;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    void assigned(DigitalCard card, UUID actorId) {
        if (card.getHolderUserId() == null || card.getHolderUserId().equals(actorId)) {
            return;
        }
        String organization = organizationDirectory.findActiveBranding(card.getOwnerOrganizationId())
                .map(OrganizationBranding::name).orElse("votre organisation");
        notificationService.enqueue(NotificationRequest.emailToUser(NotificationCategory.ORGANIZATION, "CARD_ASSIGNED",
                card.getHolderUserId(), "KayConect — Une carte " + organization + " vous est attribuée",
                "Bonjour,\n\n« " + organization + " » vous a attribué la carte numérique « " + card.getLabel()
                        + " ». Partagez-la dès maintenant par son QR Code ou son lien :\n\n" + frontendBaseUrl
                        + "/cards/assigned\n\nL'équipe KayConect\nLe contact devient connexion."));
    }
}
