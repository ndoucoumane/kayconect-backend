package com.kayconnect.cards;

import com.kayconnect.cards.application.CardAccess;
import com.kayconnect.cards.application.CardUrls;
import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.domain.DigitalCard;
import com.kayconnect.cards.domain.PublicIds;
import com.kayconnect.cards.infrastructure.CardRepository;
import com.kayconnect.common.text.PublicSlugs;
import com.kayconnect.organizations.OrganizationDirectory;
import com.kayconnect.profiles.ProfileDirectory;
import com.kayconnect.profiles.ProfileReference;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Cards, en lecture seule.
 *
 * <p>Règle de visibilité publique (unique source de vérité) : une carte est exposée si elle est
 * {@code ACTIVE}, que son profil est actif et, pour une carte d'entreprise, que l'organisation est active.
 */
@Service
@Transactional(readOnly = true)
public class CardDirectory {

    private final CardRepository cardRepository;
    private final ProfileDirectory profileDirectory;
    private final OrganizationDirectory organizationDirectory;
    private final CardUrls cardUrls;
    private final CardAccess cardAccess;

    CardDirectory(CardRepository cardRepository, ProfileDirectory profileDirectory,
            OrganizationDirectory organizationDirectory, CardUrls cardUrls, CardAccess cardAccess) {
        this.cardRepository = cardRepository;
        this.profileDirectory = profileDirectory;
        this.organizationDirectory = organizationDirectory;
        this.cardUrls = cardUrls;
        this.cardAccess = cardAccess;
    }

    /**
     * Carte que l'utilisateur courant peut gérer : la sienne, ou une carte d'entreprise de son
     * organisation s'il dispose de la permission. Lève 404 (ou 403) sinon.
     */
    public CardReference requireManageable(UUID cardId) {
        return toReference(cardAccess.requireManageable(cardId));
    }

    /**
     * Carte dont l'utilisateur courant peut consulter les statistiques : carte gérable, carte qui lui est
     * attribuée, ou carte de son organisation s'il dispose de {@code ANALYTICS_READ}.
     */
    public CardReference requireStatisticsReadable(UUID cardId) {
        return toReference(cardAccess.requireStatisticsReadable(cardId));
    }

    /** Carte par identifiant, sans contrôle d'accès (l'appelant vérifie le propriétaire). */
    public Optional<CardReference> find(UUID cardId) {
        return cardRepository.findById(cardId).map(this::toReference);
    }

    /** Cartes d'une organisation (l'appelant a vérifié les droits). */
    public List<CardReference> organizationCards(UUID organizationId) {
        return cardRepository.findByOwnerOrganizationIdOrderByCreatedAtAsc(organizationId).stream()
                .map(this::toReference).toList();
    }

    /** Cartes personnelles non archivées (consommation du quota de l'offre). */
    public long countCards(UUID userId) {
        return cardRepository.countByOwnerUserIdAndStatusNot(userId, CardStatus.ARCHIVED);
    }

    /** Cartes d'entreprise non archivées (consommation du quota de l'offre). */
    public long countOrganizationCards(UUID organizationId) {
        return cardRepository.countByOwnerOrganizationIdAndStatusNot(organizationId, CardStatus.ARCHIVED);
    }

    public Optional<CardReference> findPubliclyVisibleByPublicId(String publicId) {
        if (!PublicIds.isWellFormed(publicId)) {
            return Optional.empty();
        }
        return cardRepository.findByPublicId(publicId).filter(this::isPubliclyVisible).map(this::toReference);
    }

    public Optional<CardReference> findPubliclyVisibleByAlias(String alias) {
        if (PublicSlugs.check(alias).isPresent()) {
            return Optional.empty();
        }
        return cardRepository.findByAlias(alias).filter(this::isPubliclyVisible).map(this::toReference);
    }

    private boolean isPubliclyVisible(DigitalCard card) {
        return card.isPubliclyVisible()
                && profileDirectory.find(card.getProfileId()).map(ProfileReference::active).orElse(false)
                && (!card.isOrganizationOwned() || organizationDirectory.isActive(card.getOwnerOrganizationId()));
    }

    private CardReference toReference(DigitalCard card) {
        return new CardReference(card.getId(), card.getOwnerUserId(), card.getOwnerOrganizationId(),
                card.getHolderUserId(), card.getProfileId(), card.getPublicId(), card.getAlias(),
                cardUrls.permanentUrl(card.getPublicId()), cardUrls.aliasUrl(card.getAlias()), card.getLabel(),
                card.getHeadline(),
                card.getStatus() == CardStatus.ARCHIVED);
    }
}
