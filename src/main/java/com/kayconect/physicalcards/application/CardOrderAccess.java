package com.kayconect.physicalcards.application;

import com.kayconect.authorization.AuthorizationService;
import com.kayconect.authorization.Permission;
import com.kayconect.authorization.TenantContext;
import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.physicalcards.domain.CardOrder;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Accès aux commandes : commande personnelle, son auteur ; commande d'organisation, les membres
 * disposant de {@link Permission#BILLING_MANAGE}. Une commande inaccessible est introuvable (404).
 */
@Component
class CardOrderAccess {

    private final AuthorizationService authorizationService;

    CardOrderAccess(AuthorizationService authorizationService) {
        this.authorizationService = authorizationService;
    }

    /**
     * @param organizationId organisation cliente, ou {@code null} pour l'utilisateur courant
     */
    Customer requireCustomer(UUID organizationId) {
        if (organizationId == null) {
            return new Customer(authorizationService.personalContext().userId(), null);
        }
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.BILLING_MANAGE);
        return new Customer(context.userId(), organizationId);
    }

    /** Vérifie l'accès à la commande et renvoie l'utilisateur courant. */
    UUID requireReadable(CardOrder order) {
        if (!order.isOrganizationOrder()) {
            UUID userId = authorizationService.personalContext().userId();
            if (!userId.equals(order.getUserId())) {
                throw orderNotFound();
            }
            return userId;
        }
        TenantContext context;
        try {
            context = authorizationService.organizationContext(order.getOrganizationId());
        } catch (ResourceNotFoundException ex) {
            throw orderNotFound();
        }
        if (!context.hasPermission(Permission.BILLING_MANAGE)) {
            throw orderNotFound();
        }
        return context.userId();
    }

    static ResourceNotFoundException orderNotFound() {
        return new ResourceNotFoundException("CARD_ORDER_NOT_FOUND", "Commande introuvable.");
    }
}
