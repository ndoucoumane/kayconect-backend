package com.elyscard.cards.application;

import com.elyscard.cards.domain.DigitalCard;
import com.elyscard.notifications.NotificationCategory;
import com.elyscard.notifications.NotificationRequest;
import com.elyscard.notifications.NotificationService;
import com.elyscard.organizations.OrganizationBranding;
import com.elyscard.organizations.OrganizationDirectory;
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
            @Value("${elyscard.frontend.base-url}") String frontendBaseUrl) {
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
                card.getHolderUserId(), "ElysCard — Une carte " + organization + " vous est attribuée",
                "Bonjour,\n\n« " + organization + " » vous a attribué la carte numérique « " + card.getLabel()
                        + " ». Partagez-la dès maintenant par son QR Code ou son lien :\n\n" + frontendBaseUrl
                        + "/cards/assigned\n\nL'équipe ElysCard\nLe contact devient connexion."));
    }
}
