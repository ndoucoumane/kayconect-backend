package com.kayconect.design.application;

import com.kayconect.authorization.AuthorizationService;
import com.kayconect.cards.CardDirectory;
import com.kayconect.cards.CardReference;
import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.design.config.DesignConfig;
import com.kayconect.design.config.DesignOverrides;
import com.kayconect.design.config.DesignValidator;
import com.kayconect.design.domain.CardDesign;
import com.kayconect.design.domain.DesignTemplate;
import com.kayconect.design.domain.DesignTemplateVersion;
import com.kayconect.design.infrastructure.CardDesignRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Design des cartes de l'utilisateur courant.
 *
 * <p>Règles : un nouveau modèle doit être publié et accessible (premium) ; garder le même modèle
 * conserve la version épinglée (même s'il a été retiré depuis), sauf demande explicite de mise à
 * jour vers la dernière version ; le design résultant est toujours validé avant enregistrement.
 */
@Service
@Transactional(readOnly = true)
public class CardDesignService {

    private final CardDesignRepository cardDesignRepository;
    private final TemplateStore store;
    private final CardDirectory cardDirectory;
    private final TemplateAccessPolicy accessPolicy;
    private final AuthorizationService authorizationService;

    CardDesignService(CardDesignRepository cardDesignRepository, TemplateStore store, CardDirectory cardDirectory,
            TemplateAccessPolicy accessPolicy, AuthorizationService authorizationService) {
        this.cardDesignRepository = cardDesignRepository;
        this.store = store;
        this.cardDirectory = cardDirectory;
        this.accessPolicy = accessPolicy;
        this.authorizationService = authorizationService;
    }

    public CardDesignView get(UUID cardId) {
        return view(requireOwnedCard(cardId).id());
    }

    /**
     * @param upgradeToLatest pour le modèle déjà utilisé : passer à sa dernière version
     */
    @Transactional
    public CardDesignView apply(UUID cardId, String templateKey, DesignOverrides overrides, boolean upgradeToLatest) {
        CardReference card = requireOwnedCard(cardId);
        if (card.archived()) {
            throw new BusinessRuleException("CARD_ARCHIVED", "Une carte archivée ne peut plus être modifiée.");
        }
        Optional<CardDesign> existing = cardDesignRepository.findByCardId(card.id());
        DesignTemplate template = store.requireByKey(templateKey);
        DesignTemplateVersion version = keptVersion(existing, template, upgradeToLatest)
                .orElseGet(() -> selectableLatestVersion(template, card.ownerUserId()));

        DesignOverrides cleanOverrides = overrides == null ? DesignOverrides.NONE : overrides;
        DesignValidator.validate(cleanOverrides.applyTo(version.getConfig()));

        CardDesign design = existing.orElseGet(() -> new CardDesign(card.id(), version.getId(), cleanOverrides));
        design.apply(version.getId(), cleanOverrides);
        cardDesignRepository.saveAndFlush(design);
        return view(card.id());
    }

    /** Revient au modèle par défaut, sans personnalisation. */
    @Transactional
    public CardDesignView reset(UUID cardId) {
        CardReference card = requireOwnedCard(cardId);
        if (card.archived()) {
            throw new BusinessRuleException("CARD_ARCHIVED", "Une carte archivée ne peut plus être modifiée.");
        }
        cardDesignRepository.findByCardId(card.id()).ifPresent(cardDesignRepository::delete);
        cardDesignRepository.flush();
        return view(card.id());
    }

    /** Design résultant d'un modèle et de personnalisations, sans rien enregistrer (éditeur en direct). */
    public DesignConfig preview(String templateKey, DesignOverrides overrides) {
        authorizationService.personalContext();
        DesignTemplate template = store.requireByKey(templateKey);
        if (!template.isSelectable()) {
            throw unavailable();
        }
        return DesignValidator.validate(
                (overrides == null ? DesignOverrides.NONE : overrides).applyTo(store.latestVersion(template).getConfig()));
    }

    /** Design effectif d'une carte, sans contrôle de droits (réservé à l'API publique du module). */
    public CardDesignView resolve(UUID cardId) {
        return view(cardId);
    }

    private CardDesignView view(UUID cardId) {
        return cardDesignRepository.findByCardId(cardId)
                .map(design -> {
                    DesignTemplateVersion version = store.requireVersion(design.getTemplateVersionId());
                    DesignTemplate template = store.requireById(version.getTemplateId());
                    return new CardDesignView(cardId, template, version.getVersionNumber(), design.getOverrides(), true,
                            design.getOverrides().applyTo(version.getConfig()));
                })
                .orElseGet(() -> {
                    DesignTemplate template = store.defaultTemplate();
                    DesignTemplateVersion version = store.latestVersion(template);
                    return new CardDesignView(cardId, template, version.getVersionNumber(), DesignOverrides.NONE, false,
                            version.getConfig());
                });
    }

    /** Même modèle qu'actuellement, sans demande de mise à jour : la version épinglée est conservée. */
    private Optional<DesignTemplateVersion> keptVersion(Optional<CardDesign> existing, DesignTemplate template,
            boolean upgradeToLatest) {
        if (upgradeToLatest || existing.isEmpty()) {
            return Optional.empty();
        }
        DesignTemplateVersion current = store.requireVersion(existing.get().getTemplateVersionId());
        return current.getTemplateId().equals(template.getId()) ? Optional.of(current) : Optional.empty();
    }

    private DesignTemplateVersion selectableLatestVersion(DesignTemplate template, UUID userId) {
        if (!template.isSelectable()) {
            throw unavailable();
        }
        if (!accessPolicy.canUse(userId, template.getTier())) {
            throw new BusinessRuleException("TEMPLATE_PREMIUM", "Ce modèle est réservé aux offres premium.");
        }
        return store.latestVersion(template);
    }

    private CardReference requireOwnedCard(UUID cardId) {
        UUID userId = authorizationService.personalContext().userId();
        return cardDirectory.findOwned(cardId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable."));
    }

    private static BusinessRuleException unavailable() {
        return new BusinessRuleException("TEMPLATE_UNAVAILABLE", "Ce modèle n'est pas disponible.");
    }
}
