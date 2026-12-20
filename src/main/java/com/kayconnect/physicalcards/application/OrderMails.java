package com.kayconnect.physicalcards.application;

import com.kayconnect.common.text.Amounts;
import com.kayconnect.physicalcards.domain.CardOrder;
import com.kayconnect.physicalcards.domain.Fulfillment;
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
    private static final String SIGNATURE = "\n\nL'équipe KayConnect\nLe contact devient connexion.";

    private final PhysicalCardsProperties properties;
    private final String frontendBaseUrl;

    OrderMails(PhysicalCardsProperties properties, @Value("${kayconnect.frontend.base-url}") String frontendBaseUrl) {
        this.properties = properties;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    OrderMail placed(CardOrder order) {
        return new OrderMail("ORDER_PLACED", order.getRequestedBy(), "KayConnect — Commande " + order.getReference(),
                "Bonjour,\n\nVotre commande de cartes KayConnect est enregistrée sous la référence "
                        + order.getReference() + ".\n\nMontant à régler : " + Amounts.format(order.getTotalAmount())
                        + " " + order.getCurrency() + " (avant le " + DATE.format(order.getExpiresAt())
                        + "). Les cartes sont réservées jusqu'à cette date.\n\n" + order.getInstructions()
                        + followUp(order) + SIGNATURE);
    }

    /** Règlement manuel attendu : l'exploitation devra le constater à réception. */
    OperationsMail manualPaymentPending(CardOrder order) {
        return new OperationsMail("MANUAL_PAYMENT_PENDING", "KayConnect — Règlement attendu " + order.getReference(),
                "Commande de cartes " + order.getReference() + " : " + Amounts.format(order.getTotalAmount()) + " "
                        + order.getCurrency() + ", à régler avant le " + DATE.format(order.getExpiresAt())
                        + ".\n\nÀ confirmer dans l'administration dès réception du règlement.");
    }

    /** Commande réglée : à fabriquer. */
    OperationsMail toProduce(CardOrder order) {
        int copies = order.getItems().stream().mapToInt(item -> item.getQuantity()).sum();
        return new OperationsMail("CARD_ORDER_TO_PRODUCE", "KayConnect — Commande " + order.getReference() + " à fabriquer",
                "La commande " + order.getReference() + " est réglée : " + copies + " carte(s) à fabriquer, "
                        + (order.getFulfillment() == Fulfillment.DELIVERY
                                ? "à livrer (" + order.getDeliveryZoneName() + ")."
                                : "à retirer au point KayConnect."));
    }

    OrderMail paid(CardOrder order) {
        return new OrderMail("ORDER_PAID", order.getRequestedBy(), "KayConnect — Paiement reçu pour la commande " + order.getReference(),
                "Bonjour,\n\nNous avons bien reçu le règlement de votre commande " + order.getReference()
                        + " : vos cartes vont être fabriquées. La facture est disponible dans votre espace."
                        + followUp(order) + SIGNATURE);
    }

    OrderMail refunded(CardOrder order) {
        return new OrderMail("ORDER_REFUNDED", order.getRequestedBy(),
                "KayConnect — Commande " + order.getReference() + " remboursée",
                "Bonjour,\n\nVotre commande " + order.getReference() + " a été annulée et remboursée ("
                        + Amounts.format(order.getTotalAmount()) + " " + order.getCurrency()
                        + "). L'avoir correspondant est disponible dans vos factures." + followUp(order) + SIGNATURE);
    }

    OrderMail shipped(CardOrder order) {
        String tracking = order.getTrackingNumber() == null ? "" : " (numéro de suivi : " + order.getTrackingNumber() + ")";
        return new OrderMail("ORDER_SHIPPED", order.getRequestedBy(), "KayConnect — Commande " + order.getReference() + " expédiée",
                "Bonjour,\n\nVotre commande " + order.getReference() + " a été remise à " + order.getCarrier()
                        + tracking + ", pour livraison à " + order.getDelivery().getCity() + "." + followUp(order)
                        + SIGNATURE);
    }

    OrderMail readyForPickup(CardOrder order) {
        return new OrderMail("ORDER_READY_FOR_PICKUP", order.getRequestedBy(), "KayConnect — Commande " + order.getReference() + " prête",
                "Bonjour,\n\nVotre commande " + order.getReference() + " est prête. Vous pouvez la retirer à "
                        + "l'adresse suivante, en indiquant sa référence :\n\n" + properties.pickupAddress()
                        + followUp(order) + SIGNATURE);
    }

    private String followUp(CardOrder order) {
        return "\n\nSuivre la commande :\n\n" + frontendBaseUrl + "/card-orders/" + order.getId();
    }
}
