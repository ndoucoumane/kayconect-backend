package com.elyscard.physicalcards.domain;

import com.elyscard.common.exception.BusinessRuleException;
import com.elyscard.common.persistence.AuditableEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Commande de cartes physiques, réglée d'avance. Lignes, montants, mode de remise et adresse sont figés
 * à la commande ; chaque changement de statut est conservé pour le suivi.
 */
@Entity
@Table(name = "card_orders")
public class CardOrder extends AuditableEntity {

    @Column(name = "reference", nullable = false, updatable = false)
    private String reference;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "requested_by", nullable = false, updatable = false)
    private UUID requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CardOrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "fulfillment", nullable = false, updatable = false)
    private Fulfillment fulfillment;

    @Column(name = "delivery_zone_id", updatable = false)
    private UUID deliveryZoneId;

    @Column(name = "delivery_zone_name", updatable = false)
    private String deliveryZoneName;

    @Embedded
    private DeliveryDetails delivery;

    @ElementCollection
    @CollectionTable(name = "card_order_items", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<CardOrderItem> items = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "card_order_status_changes", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<OrderStatusChange> history = new ArrayList<>();

    @Column(name = "items_amount", nullable = false, updatable = false)
    private long itemsAmount;

    @Column(name = "delivery_fee", nullable = false, updatable = false)
    private long deliveryFee;

    @Column(name = "total_amount", nullable = false, updatable = false)
    private long totalAmount;

    /** Carte incluse dans une offre : support et livraison offerts, rien à régler. */
    @Column(name = "included", nullable = false, updatable = false)
    private boolean included;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Column(name = "provider", nullable = false)
    private String provider;

    @Column(name = "provider_reference")
    private String providerReference;

    @Column(name = "instructions")
    private String instructions;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "confirmed_by")
    private UUID confirmedBy;

    @Column(name = "invoice_id")
    private UUID invoiceId;

    @Column(name = "carrier")
    private String carrier;

    @Column(name = "tracking_number")
    private String trackingNumber;

    @Column(name = "shipped_at")
    private Instant shippedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "canceled_at")
    private Instant canceledAt;

    @Column(name = "refunded_at")
    private Instant refundedAt;

    @Column(name = "refund_reference")
    private String refundReference;

    @Column(name = "credit_note_id")
    private UUID creditNoteId;

    protected CardOrder() {
    }

    /**
     * @param userId         client particulier, ou {@code null}
     * @param organizationId client organisation, ou {@code null}
     * @param zone           zone de livraison, {@code null} pour un retrait
     */
    public CardOrder(String reference, UUID userId, UUID organizationId, UUID requestedBy, Fulfillment fulfillment,
            DeliveryZone zone, DeliveryDetails delivery, List<CardOrderItem> items, Instant now, Instant expiresAt) {
        if ((userId == null) == (organizationId == null)) {
            throw new IllegalArgumentException("Exactly one of userId and organizationId is required");
        }
        if ((fulfillment == Fulfillment.DELIVERY) != (zone != null)) {
            throw new IllegalArgumentException("A delivery zone is required for deliveries only");
        }
        if (fulfillment == Fulfillment.DELIVERY && !delivery.hasAddress()) {
            throw new BusinessRuleException("DELIVERY_ADDRESS_REQUIRED",
                    "L'adresse, la ville et le pays sont requis pour une livraison.");
        }
        if (items.isEmpty()) {
            throw new IllegalArgumentException("An order has at least one item");
        }
        this.reference = Objects.requireNonNull(reference, "reference");
        this.userId = userId;
        this.organizationId = organizationId;
        this.requestedBy = Objects.requireNonNull(requestedBy, "requestedBy");
        this.fulfillment = Objects.requireNonNull(fulfillment, "fulfillment");
        this.delivery = Objects.requireNonNull(delivery, "delivery");
        this.items.addAll(items);
        this.itemsAmount = items.stream().mapToLong(CardOrderItem::getAmount).reduce(0, Math::addExact);
        if (zone != null) {
            this.deliveryZoneId = zone.getId();
            this.deliveryZoneName = zone.getName();
            this.deliveryFee = zone.getFee();
        }
        this.totalAmount = Math.addExact(itemsAmount, deliveryFee);
        this.currency = CardProduct.CURRENCY;
        this.provider = "NONE";
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        this.status = CardOrderStatus.PENDING_PAYMENT;
        this.history.add(new OrderStatusChange(status, null, now, requestedBy));
    }

    /**
     * Commande de la carte incluse dans une offre : une ligne à prix nul, livraison offerte. Elle est
     * réglée aussitôt créée, sans prestataire de paiement.
     */
    public static CardOrder included(String reference, UUID userId, UUID organizationId, UUID requestedBy,
            Fulfillment fulfillment, DeliveryZone zone, DeliveryDetails delivery, CardOrderItem item, Instant now,
            Instant expiresAt) {
        if (item.getUnitPrice() != 0) {
            throw new IllegalArgumentException("An included card is free");
        }
        CardOrder order = new CardOrder(reference, userId, organizationId, requestedBy, fulfillment, zone, delivery,
                List.of(item), now, expiresAt);
        order.included = true;
        order.deliveryFee = 0;
        order.totalAmount = 0;
        return order;
    }

    /** Statut effectif : une commande non réglée à son échéance est expirée. */
    public CardOrderStatus statusAt(Instant now) {
        return status == CardOrderStatus.PENDING_PAYMENT && !expiresAt.isAfter(now) ? CardOrderStatus.EXPIRED : status;
    }

    public boolean isPendingAt(Instant now) {
        return statusAt(now) == CardOrderStatus.PENDING_PAYMENT;
    }

    public void initiatedWith(String providerName, String providerInstructions) {
        this.provider = Objects.requireNonNull(providerName, "provider");
        this.instructions = providerInstructions;
    }

    /**
     * @param confirmedByUserId administrateur qui a constaté le règlement, ou {@code null} (notification du
     *                          prestataire)
     */
    public void markPaid(Instant now, String externalReference, UUID confirmedByUserId) {
        requirePending(now);
        this.paidAt = now;
        this.providerReference = externalReference;
        this.confirmedBy = confirmedByUserId;
        changeStatus(CardOrderStatus.PAID, null, now, confirmedByUserId);
    }

    public void invoicedBy(UUID issuedInvoiceId) {
        this.invoiceId = issuedInvoiceId;
    }

    /** Annulation, possible seulement avant paiement (aucun remboursement n'est géré). */
    public void cancel(Instant now, UUID canceledBy, String note) {
        requirePending(now);
        this.canceledAt = now;
        changeStatus(CardOrderStatus.CANCELED, note, now, canceledBy);
    }

    /**
     * Remboursement d'une commande réglée dont la fabrication n'a pas commencé.
     *
     * @param externalReference référence du remboursement chez le prestataire, ou {@code null}
     */
    public void refund(Instant now, UUID refundedBy, String externalReference, UUID issuedCreditNoteId, String note) {
        if (status != CardOrderStatus.PAID) {
            throw new BusinessRuleException("ORDER_NOT_REFUNDABLE",
                    "Seule une commande réglée dont la fabrication n'a pas commencé peut être remboursée.");
        }
        this.refundedAt = now;
        this.refundReference = externalReference;
        this.creditNoteId = Objects.requireNonNull(issuedCreditNoteId, "creditNoteId");
        changeStatus(CardOrderStatus.REFUNDED, note, now, refundedBy);
    }

    /** Enregistre l'expiration d'une commande non réglée à son échéance. */
    public void expire(Instant now) {
        if (status != CardOrderStatus.PENDING_PAYMENT || expiresAt.isAfter(now)) {
            throw new IllegalStateException("Order " + reference + " is not expired");
        }
        changeStatus(CardOrderStatus.EXPIRED, null, now, null);
    }

    /**
     * Fait progresser une commande réglée : fabrication, puis expédition (livraison) ou mise à
     * disposition (retrait), puis remise.
     *
     * @param carrier        transporteur, requis pour une expédition
     * @param trackingNumber numéro de suivi du transporteur, facultatif
     */
    public void advance(CardOrderStatus target, Instant now, UUID changedBy, String carrier, String trackingNumber,
            String note) {
        CardOrderStatus expected = switch (target) {
            case IN_PRODUCTION -> CardOrderStatus.PAID;
            case SHIPPED, READY_FOR_PICKUP -> CardOrderStatus.IN_PRODUCTION;
            case DELIVERED -> fulfillment == Fulfillment.DELIVERY
                    ? CardOrderStatus.SHIPPED
                    : CardOrderStatus.READY_FOR_PICKUP;
            default -> null;
        };
        if (expected == null || status != expected
                || (target == CardOrderStatus.SHIPPED && fulfillment != Fulfillment.DELIVERY)
                || (target == CardOrderStatus.READY_FOR_PICKUP && fulfillment != Fulfillment.PICKUP)) {
            throw new BusinessRuleException("ORDER_TRANSITION_INVALID",
                    "Une commande « " + statusAt(now) + " » ne peut pas passer au statut « " + target + " ».");
        }
        if (target == CardOrderStatus.SHIPPED) {
            if (carrier == null) {
                throw new BusinessRuleException("CARRIER_REQUIRED", "Le transporteur est requis pour une expédition.");
            }
            this.carrier = carrier;
            this.trackingNumber = trackingNumber;
            this.shippedAt = now;
        }
        if (target == CardOrderStatus.DELIVERED) {
            this.deliveredAt = now;
        }
        changeStatus(target, note, now, changedBy);
    }

    private void changeStatus(CardOrderStatus target, String note, Instant now, UUID changedBy) {
        this.status = target;
        this.history.add(new OrderStatusChange(target, note, now, changedBy));
    }

    private void requirePending(Instant now) {
        if (!isPendingAt(now)) {
            throw new BusinessRuleException("ORDER_NOT_PENDING", "Cette commande n'est plus en attente de paiement.");
        }
    }

    public boolean isOrganizationOrder() {
        return organizationId != null;
    }

    /** Titulaire de la commande : l'organisation, sinon l'utilisateur. */
    public UUID customerId() {
        return organizationId != null ? organizationId : userId;
    }

    public String getReference() {
        return reference;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public CardOrderStatus getStatus() {
        return status;
    }

    public Fulfillment getFulfillment() {
        return fulfillment;
    }

    public UUID getDeliveryZoneId() {
        return deliveryZoneId;
    }

    public String getDeliveryZoneName() {
        return deliveryZoneName;
    }

    public DeliveryDetails getDelivery() {
        return delivery;
    }

    public List<CardOrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public List<OrderStatusChange> getHistory() {
        return Collections.unmodifiableList(history);
    }

    public long getItemsAmount() {
        return itemsAmount;
    }

    public long getDeliveryFee() {
        return deliveryFee;
    }

    public boolean isIncluded() {
        return included;
    }

    public long getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public String getInstructions() {
        return instructions;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public UUID getConfirmedBy() {
        return confirmedBy;
    }

    public UUID getInvoiceId() {
        return invoiceId;
    }

    public String getCarrier() {
        return carrier;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public Instant getShippedAt() {
        return shippedAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public Instant getCanceledAt() {
        return canceledAt;
    }

    public Instant getRefundedAt() {
        return refundedAt;
    }

    public String getRefundReference() {
        return refundReference;
    }

    public UUID getCreditNoteId() {
        return creditNoteId;
    }
}
