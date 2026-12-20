package com.kayconnect.design.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.design.TemplateAccessPolicy;
import com.kayconnect.design.config.DesignConfig;
import com.kayconnect.design.config.DesignOverrides;
import com.kayconnect.design.domain.CardDesign;
import com.kayconnect.design.domain.DesignTemplate;
import com.kayconnect.design.domain.DesignTemplateVersion;
import com.kayconnect.design.infrastructure.CardDesignRepository;
import com.kayconnect.design.infrastructure.OrganizationDesignRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Design des cartes. Une carte personnelle se personnalise librement ; une carte d'entreprise suit
 * le design imposé par son organisation ({@link OrganizationDesignService}).
 */
@Service
@Transactional(readOnly = true)
public class CardDesignService {

    private final CardDesignRepository cardDesignRepository;
    private final OrganizationDesignRepository organizationDesignRepository;
    private final TemplateStore store;
    private final DesignSelection selection;
    private final CardDirectory cardDirectory;
    private final AuthorizationService authorizationService;
    private final TemplateAccessPolicy accessPolicy;

    CardDesignService(CardDesignRepository cardDesignRepository, OrganizationDesignRepository organizationDesignRepository,
            TemplateStore store, DesignSelection selection, CardDirectory cardDirectory,
            AuthorizationService authorizationService, TemplateAccessPolicy accessPolicy) {
        this.cardDesignRepository = cardDesignRepository;
        this.organizationDesignRepository = organizationDesignRepository;
        this.store = store;
        this.selection = selection;
        this.cardDirectory = cardDirectory;
        this.authorizationService = authorizationService;
        this.accessPolicy = accessPolicy;
    }

    public CardDesignView get(UUID cardId) {
        return resolve(cardDirectory.requireManageable(cardId));
    }

    /**
     * @param upgradeToLatest pour le modèle déjà utilisé : passer à sa dernière version
     */
    @Transactional
    public CardDesignView apply(UUID cardId, String templateKey, DesignOverrides overrides, boolean upgradeToLatest) {
        CardReference card = requirePersonalAndEditable(cardId);
        CardDesign existing = cardDesignRepository.findByCardId(card.id()).orElse(null);
        DesignTemplateVersion version = selection.select(existing == null ? null : existing.getTemplateVersionId(),
                templateKey, overrides, upgradeToLatest,
                accessPolicy.premiumAllowed(authorizationService.personalContext().userId()));
        DesignOverrides cleanOverrides = DesignSelection.clean(overrides);
        CardDesign design = existing == null ? new CardDesign(card.id(), version.getId(), cleanOverrides) : existing;
        design.apply(version.getId(), cleanOverrides);
        cardDesignRepository.saveAndFlush(design);
        return resolve(card);
    }

    /** Revient au modèle par défaut, sans personnalisation. */
    @Transactional
    public CardDesignView reset(UUID cardId) {
        CardReference card = requirePersonalAndEditable(cardId);
        cardDesignRepository.findByCardId(card.id()).ifPresent(cardDesignRepository::delete);
        cardDesignRepository.flush();
        return resolve(card);
    }

    /** Design résultant d'un modèle et de personnalisations, sans rien enregistrer (éditeur en direct). */
    public DesignConfig preview(String templateKey, DesignOverrides overrides) {
        authorizationService.personalContext();
        return selection.preview(templateKey, overrides);
    }

    /**
     * Design effectif d'une carte, sans contrôle de droits (réservé à l'API publique du module) :
     * design de l'organisation pour une carte d'entreprise, sinon celui de la carte, sinon le défaut.
     */
    public CardDesignView resolve(CardReference card) {
        if (card.organizationOwned()) {
            return organizationDesignRepository.findByOrganizationId(card.ownerOrganizationId())
                    .map(design -> view(card.id(), design.getTemplateVersionId(), design.getOverrides(), true, true))
                    .orElseGet(() -> defaultView(card.id(), true));
        }
        return cardDesignRepository.findByCardId(card.id())
                .map(design -> view(card.id(), design.getTemplateVersionId(), design.getOverrides(), true, false))
                .orElseGet(() -> defaultView(card.id(), false));
    }

    CardDesignView view(UUID cardId, UUID versionId, DesignOverrides overrides, boolean customized, boolean managed) {
        DesignTemplateVersion version = store.requireVersion(versionId);
        DesignTemplate template = store.requireById(version.getTemplateId());
        return new CardDesignView(cardId, template, version.getVersionNumber(), overrides, customized, managed,
                overrides.applyTo(version.getConfig()));
    }

    CardDesignView defaultView(UUID cardId, boolean managed) {
        DesignTemplate template = store.defaultTemplate();
        DesignTemplateVersion version = store.latestVersion(template);
        return new CardDesignView(cardId, template, version.getVersionNumber(), DesignOverrides.NONE, false, managed,
                version.getConfig());
    }

    private CardReference requirePersonalAndEditable(UUID cardId) {
        CardReference card = cardDirectory.requireManageable(cardId);
        if (card.organizationOwned()) {
            throw new BusinessRuleException("DESIGN_MANAGED_BY_ORGANIZATION",
                    "Le design des cartes d'entreprise est défini par l'organisation.");
        }
        if (card.archived()) {
            throw new BusinessRuleException("CARD_ARCHIVED", "Une carte archivée ne peut plus être modifiée.");
        }
        return card;
    }
}
