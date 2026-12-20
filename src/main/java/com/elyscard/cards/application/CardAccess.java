package com.elyscard.cards.application;

import com.elyscard.authorization.AuthorizationService;
import com.elyscard.authorization.Permission;
import com.elyscard.authorization.TenantContext;
import com.elyscard.cards.domain.DigitalCard;
import com.elyscard.cards.infrastructure.CardRepository;
import com.elyscard.common.exception.ResourceNotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Règle unique d'accès en gestion à une carte :
 * <ul>
 *   <li>carte personnelle : son propriétaire uniquement ;</li>
 *   <li>carte d'entreprise : les membres disposant de {@link Permission#ORGANIZATION_CARDS_MANAGE}
 *       dans l'organisation propriétaire (le titulaire seul ne la gère pas).</li>
 * </ul>
 * Dans tous les autres cas la carte est traitée comme inexistante (404).
 */
@Component
public class CardAccess {

    private final CardRepository cardRepository;
    private final AuthorizationService authorizationService;

    CardAccess(CardRepository cardRepository, AuthorizationService authorizationService) {
        this.cardRepository = cardRepository;
        this.authorizationService = authorizationService;
    }

    public DigitalCard requireManageable(UUID cardId) {
        TenantContext context = authorizationService.personalContext();
        DigitalCard card = cardRepository.findById(cardId).orElseThrow(CardAccess::notFound);
        if (context.userId().equals(card.getOwnerUserId())) {
            return card;
        }
        if (card.isOrganizationOwned()) {
            authorizationService.requirePermission(card.getOwnerOrganizationId(), Permission.ORGANIZATION_CARDS_MANAGE);
            return card;
        }
        throw notFound();
    }

    /**
     * Lecture des statistiques : comme la gestion, plus le titulaire d'une carte d'entreprise et les
     * membres disposant de {@link Permission#ANALYTICS_READ}.
     */
    public DigitalCard requireStatisticsReadable(UUID cardId) {
        TenantContext context = authorizationService.personalContext();
        DigitalCard card = cardRepository.findById(cardId).orElseThrow(CardAccess::notFound);
        if (context.userId().equals(card.getOwnerUserId()) || context.userId().equals(card.getHolderUserId())) {
            return card;
        }
        if (card.isOrganizationOwned()) {
            TenantContext organization = authorizationService.organizationContext(card.getOwnerOrganizationId());
            if (organization.hasPermission(Permission.ANALYTICS_READ)
                    || organization.hasPermission(Permission.ORGANIZATION_CARDS_MANAGE)) {
                return card;
            }
            authorizationService.requirePermission(organization, Permission.ANALYTICS_READ);
        }
        throw notFound();
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable.");
    }
}
