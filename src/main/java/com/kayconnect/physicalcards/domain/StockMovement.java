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
 * Mouvement de stock d'un support, avec le stock qui en résulte. Jamais modifié.
 */
@Entity
@Table(name = "stock_movements")
public class StockMovement extends AuditableEntity {

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false)
    private StockMovementKind kind;

    @Column(name = "quantity", nullable = false, updatable = false)
    private int quantity;

    @Column(name = "stock_after", nullable = false, updatable = false)
    private int stockAfter;

    @Column(name = "order_id", updatable = false)
    private UUID orderId;

    @Column(name = "note", updatable = false)
    private String note;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected StockMovement() {
    }

    /**
     * @param quantity variation signée du stock
     * @param orderId  commande qui réserve ou libère, sinon {@code null}
     */
    public StockMovement(UUID productId, StockMovementKind kind, int quantity, int stockAfter, UUID orderId,
            String note, Instant occurredAt) {
        this.productId = Objects.requireNonNull(productId, "productId");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.quantity = quantity;
        this.stockAfter = stockAfter;
        this.orderId = orderId;
        this.note = note;
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
    }

    public UUID getProductId() {
        return productId;
    }

    public StockMovementKind getKind() {
        return kind;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getStockAfter() {
        return stockAfter;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getNote() {
        return note;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
