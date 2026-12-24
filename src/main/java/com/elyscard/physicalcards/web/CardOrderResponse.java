package com.elyscard.physicalcards.web;

import com.elyscard.physicalcards.application.CardOrderDetails;
import com.elyscard.physicalcards.domain.CardOrder;
import com.elyscard.physicalcards.domain.CardOrderItem;
import com.elyscard.physicalcards.domain.CardOrderStatus;
import com.elyscard.physicalcards.domain.DeliveryDetails;
import com.elyscard.physicalcards.domain.Fulfillment;
import com.elyscard.physicalcards.domain.OrderStatusChange;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Commande de cartes. Les listes ne renvoient que le résumé (sans lignes, suivi ni cartes physiques).
 */
public record CardOrderResponse(
        UUID id,
        @Schema(description = "Référence à rappeler lors du règlement", example = "CMD-7QH4M2XA") String reference,
        @Schema(description = "Organisation cliente ; absent pour une commande personnelle") UUID organizationId,
        @Schema(description = "Statut effectif (une commande non réglée à son échéance est EXPIRED)") CardOrderStatus status,
        Fulfillment fulfillment,
        String deliveryZoneName,
        Delivery delivery,
        List<Item> items,
        long itemsAmount,
        long deliveryFee,
        @Schema(description = "Montant à régler") long totalAmount,
        @Schema(description = "Carte incluse dans une offre : offerte, réglée dès la commande") boolean included,
        String currency,
        String provider,
        @Schema(description = "Consignes de règlement, tant que la commande est en attente") String instructions,
        @Schema(description = "Date limite de règlement") Instant expiresAt,
        Instant paidAt,
        @Schema(description = "Facture émise au paiement (GET /api/v1/invoices/{id})") UUID invoiceId,
        String invoiceNumber,
        String carrier,
        String trackingNumber,
        Instant shippedAt,
        Instant deliveredAt,
        Instant canceledAt,
        @Schema(description = "Remboursement : date") Instant refundedAt,
        @Schema(description = "Remboursement : avoir émis (GET /api/v1/invoices/{id})") UUID creditNoteId,
        @Schema(description = "Suivi : chaque changement de statut") List<StatusChange> history,
        @Schema(description = "Exemplaires produits au paiement") List<PhysicalCardResponse> physicalCards,
        Instant createdAt,
        @Schema(description = "Administration uniquement : utilisateur ayant commandé") UUID requestedBy,
        @Schema(description = "Administration uniquement : référence de l'opération chez le prestataire")
        String providerReference,
        @Schema(description = "Administration uniquement : administrateur ayant confirmé le règlement") UUID confirmedBy) {

    @Schema(name = "CardOrderDelivery")
    public record Delivery(String recipientName, String recipientPhone, String addressLine, String city,
            String countryCode, String notes) {

        static Delivery from(DeliveryDetails details) {
            return new Delivery(details.getRecipientName(), details.getRecipientPhone(), details.getAddressLine(),
                    details.getCity(), details.getCountryCode(), details.getNotes());
        }
    }

    @Schema(name = "CardOrderItem")
    public record Item(String productCode, String productName, long unitPrice, int quantity, long amount,
            UUID digitalCardId, String printedName, String printedTitle) {

        static Item from(CardOrderItem item) {
            return new Item(item.getProductCode(), item.getProductName(), item.getUnitPrice(), item.getQuantity(),
                    item.getAmount(), item.getDigitalCardId(), item.getPrintedName(), item.getPrintedTitle());
        }
    }

    @Schema(name = "CardOrderStatusChange")
    public record StatusChange(CardOrderStatus status, String note, Instant changedAt) {

        static StatusChange from(OrderStatusChange change) {
            return new StatusChange(change.getStatus(), change.getNote(), change.getChangedAt());
        }
    }

    static CardOrderResponse summary(CardOrderDetails details) {
        return of(details, false, false);
    }

    static CardOrderResponse detail(CardOrderDetails details) {
        return of(details, true, false);
    }

    static CardOrderResponse summaryForAdministration(CardOrderDetails details) {
        return of(details, false, true);
    }

    static CardOrderResponse detailForAdministration(CardOrderDetails details) {
        return of(details, true, true);
    }

    private static CardOrderResponse of(CardOrderDetails details, boolean full, boolean administration) {
        CardOrder order = details.order();
        return new CardOrderResponse(order.getId(), order.getReference(), order.getOrganizationId(), details.status(),
                order.getFulfillment(), order.getDeliveryZoneName(),
                full ? Delivery.from(order.getDelivery()) : null,
                full ? details.items().stream().map(Item::from).toList() : null,
                order.getItemsAmount(), order.getDeliveryFee(), order.getTotalAmount(), order.isIncluded(),
                order.getCurrency(),
                order.getProvider(),
                details.status() == CardOrderStatus.PENDING_PAYMENT ? order.getInstructions() : null,
                order.getExpiresAt(), order.getPaidAt(), order.getInvoiceId(), details.invoiceNumber(),
                order.getCarrier(), order.getTrackingNumber(), order.getShippedAt(), order.getDeliveredAt(),
                order.getCanceledAt(), order.getRefundedAt(), order.getCreditNoteId(),
                full ? details.history().stream().map(StatusChange::from).toList() : null,
                full ? details.physicalCards().stream().map(PhysicalCardResponse::from).toList() : null,
                order.getCreatedAt(),
                administration ? order.getRequestedBy() : null,
                administration ? order.getProviderReference() : null,
                administration ? order.getConfirmedBy() : null);
    }
}
