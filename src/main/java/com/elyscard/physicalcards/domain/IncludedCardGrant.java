package com.elyscard.physicalcards.domain;

import com.elyscard.common.exception.BusinessRuleException;
import com.elyscard.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

/**
 * Carte physique offerte par le paiement d'une offre d'abonnement, puis commandée gratuitement par
 * le client (une seule commande par carte accordée).
 */
@Entity
@Table(name = "included_card_grants")
public class IncludedCardGrant extends AuditableEntity {

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "plan_name", nullable = false, updatable = false)
    private String planName;

    @Column(name = "order_id")
    private UUID orderId;

    protected IncludedCardGrant() {
    }

    /**
     * @param userId         titulaire particulier, ou {@code null}
     * @param organizationId titulaire organisation, ou {@code null}
     */
    public IncludedCardGrant(UUID paymentId, UUID userId, UUID organizationId, CardProduct product, String planName) {
        if ((userId == null) == (organizationId == null)) {
            throw new IllegalArgumentException("Exactly one of userId and organizationId is required");
        }
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId");
        this.userId = userId;
        this.organizationId = organizationId;
        this.productId = product.getId();
        this.planName = Objects.requireNonNull(planName, "planName");
    }

    public void orderedWith(UUID cardOrderId) {
        if (orderId != null) {
            throw new BusinessRuleException("INCLUDED_CARD_ALREADY_ORDERED", "Cette carte incluse a déjà été commandée.");
        }
        this.orderId = Objects.requireNonNull(cardOrderId, "cardOrderId");
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getPlanName() {
        return planName;
    }

    public UUID getOrderId() {
        return orderId;
    }
}
