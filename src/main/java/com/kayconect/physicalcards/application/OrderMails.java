package com.kayconect.physicalcards.application;

import com.kayconect.common.text.Amounts;
import com.kayconect.physicalcards.domain.CardOrder;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Rédaction des emails de commande (texte brut), adressés à l'auteur de la commande.
 */
@Component
class OrderMails {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
            .withZone(ZoneOffset.UTC);
    private static final String SIGNATURE = "\n\nL'équipe KayConect\nLe contact devient connexion.";

    private final PhysicalCardsProperties properties;
    private final String frontendBaseUrl;

    OrderMails(PhysicalCardsProperties properties, @Value("${kayconect.frontend.base-url}") String frontendBaseUrl) {
        this.properties = properties;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    OrderMail placed(CardOrder order) {
        return new OrderMail(order.getRequestedBy(), "KayConect — Commande " + order.getReference(),
                "Bonjour,\n\nVotre commande de cartes KayConect est enregistrée sous la référence "
                        + order.getReference() + ".\n\nMontant à régler : " + Amounts.format(order.getTotalAmount())
                        + " " + order.getCurrency() + " (avant le " + DATE.format(order.getExpiresAt())
                        + "). Les cartes sont réservées jusqu'à cette date.\n\n" + order.getInstructions()
                        + followUp(order) + SIGNATURE);
    }

    OrderMail paid(CardOrder order) {
        return new OrderMail(order.getRequestedBy(), "KayConect — Paiement reçu pour la commande " + order.getReference(),
                "Bonjour,\n\nNous avons bien reçu le règlement de votre commande " + order.getReference()
                        + " : vos cartes vont être fabriquées. La facture est disponible dans votre espace."
                        + followUp(order) + SIGNATURE);
    }

    OrderMail shipped(CardOrder order) {
        String tracking = order.getTrackingNumber() == null ? "" : " (numéro de suivi : " + order.getTrackingNumber() + ")";
        return new OrderMail(order.getRequestedBy(), "KayConect — Commande " + order.getReference() + " expédiée",
                "Bonjour,\n\nVotre commande " + order.getReference() + " a été remise à " + order.getCarrier()
                        + tracking + ", pour livraison à " + order.getDelivery().getCity() + "." + followUp(order)
                        + SIGNATURE);
    }

    OrderMail readyForPickup(CardOrder order) {
        return new OrderMail(order.getRequestedBy(), "KayConect — Commande " + order.getReference() + " prête",
                "Bonjour,\n\nVotre commande " + order.getReference() + " est prête. Vous pouvez la retirer à "
                        + "l'adresse suivante, en indiquant sa référence :\n\n" + properties.pickupAddress()
                        + followUp(order) + SIGNATURE);
    }

    private String followUp(CardOrder order) {
        return "\n\nSuivre la commande :\n\n" + frontendBaseUrl + "/card-orders/" + order.getId();
    }
}
