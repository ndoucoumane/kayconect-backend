package com.kayconnect.physicalcards.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Exemplaire physique payé, distinct de la carte numérique à laquelle il est lié. Il porte l'URL
 * publique permanente de celle-ci (QR Code imprimé, puis puce NFC au lot 13) : modifier la carte
 * numérique ne demande jamais de réimprimer le support. Le lien est figé, car le QR Code est imprimé.
 */
@Entity
@Table(name = "physical_cards")
public class PhysicalCard extends AuditableEntity {

    @Column(name = "serial_number", nullable = false, updatable = false)
    private String serialNumber;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "item_position", nullable = false, updatable = false)
    private int itemPosition;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Enumerated(EnumType.STRING)
    @Column(name = "material", nullable = false, updatable = false)
    private CardMaterial material;

    @Enumerated(EnumType.STRING)
    @Column(name = "technology", nullable = false, updatable = false)
    private CardTechnology technology;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "digital_card_id", nullable = false, updatable = false)
    private UUID digitalCardId;

    @Column(name = "encoded_url", nullable = false, updatable = false)
    private String encodedUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PhysicalCardStatus status;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    protected PhysicalCard() {
    }

    public PhysicalCard(String serialNumber, CardOrder order, int itemPosition, CardProduct product,
            UUID digitalCardId, String encodedUrl) {
        this.serialNumber = Objects.requireNonNull(serialNumber, "serialNumber");
        this.orderId = order.getId();
        this.itemPosition = itemPosition;
        this.productId = product.getId();
        this.material = product.getMaterial();
        this.technology = product.getTechnology();
        this.userId = order.getUserId();
        this.organizationId = order.getOrganizationId();
        this.digitalCardId = Objects.requireNonNull(digitalCardId, "digitalCardId");
        this.encodedUrl = Objects.requireNonNull(encodedUrl, "encodedUrl");
        this.status = PhysicalCardStatus.PENDING_DELIVERY;
    }

    public void cancel() {
        this.status = PhysicalCardStatus.CANCELED;
    }

    public void markDelivered(Instant now) {
        this.status = PhysicalCardStatus.DELIVERED;
        this.deliveredAt = now;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public int getItemPosition() {
        return itemPosition;
    }

    public UUID getProductId() {
        return productId;
    }

    public CardMaterial getMaterial() {
        return material;
    }

    public CardTechnology getTechnology() {
        return technology;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getDigitalCardId() {
        return digitalCardId;
    }

    public String getEncodedUrl() {
        return encodedUrl;
    }

    public PhysicalCardStatus getStatus() {
        return status;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }
}
