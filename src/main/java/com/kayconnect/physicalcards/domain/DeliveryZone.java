package com.kayconnect.physicalcards.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Zone de livraison à forfait. Le code est fixe ; libellé, forfait et disponibilité sont modifiables
 * par l'administration et ne touchent pas les commandes déjà passées.
 */
@Entity
@Table(name = "delivery_zones")
public class DeliveryZone extends AuditableEntity {

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "fee", nullable = false)
    private long fee;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Column(name = "available", nullable = false)
    private boolean available;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected DeliveryZone() {
    }

    public DeliveryZone(String code, Settings settings) {
        this.code = Objects.requireNonNull(code, "code");
        this.currency = CardProduct.CURRENCY;
        update(settings);
    }

    public record Settings(String name, long fee, boolean available, int displayOrder) {
    }

    public void update(Settings settings) {
        this.name = Objects.requireNonNull(settings.name(), "name");
        this.fee = settings.fee();
        this.available = settings.available();
        this.displayOrder = settings.displayOrder();
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public long getFee() {
        return fee;
    }

    public String getCurrency() {
        return currency;
    }

    public boolean isAvailable() {
        return available;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }
}
