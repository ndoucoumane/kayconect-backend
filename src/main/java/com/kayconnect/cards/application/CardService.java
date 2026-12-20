package com.kayconnect.cards.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.TenantContext;
import com.kayconnect.cards.CardQuotaPolicy;
import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.domain.DigitalCard;
import com.kayconnect.cards.domain.PublicIds;
import com.kayconnect.cards.infrastructure.CardRepository;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.common.text.PublicSlugs;
import com.kayconnect.profiles.ProfileDirectory;
import com.kayconnect.profiles.ProfileReference;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion des cartes numériques de l'utilisateur courant.
 *
 * <p>Règles : une carte est toujours associée à un profil de son propriétaire ; elle ne peut être
 * publiée ou réactivée que si ce profil est actif ; au plus {@link CardQuotaPolicy} cartes non
 * archivées (par utilisateur ou par organisation) ; une seule carte principale par utilisateur.
 */
@Service
@Transactional(readOnly = true)
public class CardService {

    private static final int MAX_PUBLIC_ID_ATTEMPTS = 5;
    private static final int MAX_LABEL_LENGTH = 100;
    private static final String COPY_SUFFIX = " (copie)";

    private final CardRepository cardRepository;
    private final ProfileDirectory profileDirectory;
    private final AuthorizationService authorizationService;
    private final CardQuotaPolicy quotaPolicy;
    private final CardAccess cardAccess;
    private final AuditLog auditLog;

    CardService(
            CardRepository cardRepository,
            ProfileDirectory profileDirectory,
            AuthorizationService authorizationService,
            CardQuotaPolicy quotaPolicy,
            CardAccess cardAccess, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.cardRepository = cardRepository;
        this.profileDirectory = profileDirectory;
        this.authorizationService = authorizationService;
        this.quotaPolicy = quotaPolicy;
        this.cardAccess = cardAccess;
    }

    /**
     * Crée une carte en brouillon. La première carte non archivée devient la carte principale.
     */
    @Transactional
    public DigitalCard create(UUID profileId, String label, String headline, String alias) {
        TenantContext context = authorizationService.personalContext();
        requireOwnedProfile(profileId, context.userId());
        cardRepository.lockOwner(context.userId());
        requireQuota(context.userId());

        DigitalCard card = new DigitalCard(context.userId(), profileId, uniquePublicId(), label, headline);
        if (alias != null) {
            card.changeAlias(reserveAlias(alias));
        }
        if (cardRepository.findByOwnerUserIdAndPrimaryTrue(context.userId()).isEmpty()) {
            card.markPrimary(true);
        }
        return cardRepository.saveAndFlush(card);
    }

    public Page<DigitalCard> list(CardStatus status, UUID profileId, Pageable pageable) {
        TenantContext context = authorizationService.personalContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Order.desc("primary"), Sort.Order.asc("createdAt"), Sort.Order.asc("id")));
        return cardRepository.search(context.userId(), status, profileId, sorted);
    }

    public DigitalCard get(UUID cardId) {
        return requireOwnedCard(cardId);
    }

    /**
     * Modifie la présentation et éventuellement le profil associé ; l'URL publique ne change pas.
     */
    @Transactional
    public DigitalCard update(UUID cardId, UUID profileId, String label, String headline) {
        DigitalCard card = requireOwnedCard(cardId);
        card.requireNotArchived();
        if (!profileId.equals(card.getProfileId())) {
            ProfileReference profile = requireCompatibleProfile(card, profileId);
            if (card.getStatus() == CardStatus.ACTIVE && !profile.active()) {
                throw profileInactive();
            }
        }
        card.updatePresentation(profileId, label, headline);
        return cardRepository.saveAndFlush(card);
    }

    @Transactional
    public DigitalCard changeAlias(UUID cardId, String alias) {
        DigitalCard card = requireOwnedCard(cardId);
        card.requireNotArchived();
        if (!alias.equals(card.getAlias())) {
            card.changeAlias(reserveAlias(alias));
            cardRepository.saveAndFlush(card);
        }
        return card;
    }

    @Transactional
    public DigitalCard removeAlias(UUID cardId) {
        DigitalCard card = requireOwnedCard(cardId);
        card.requireNotArchived();
        card.changeAlias(null);
        return cardRepository.saveAndFlush(card);
    }

    public AliasAvailability checkAlias(String alias) {
        authorizationService.personalContext();
        Optional<PublicSlugs.Problem> problem = PublicSlugs.check(alias);
        if (problem.isPresent()) {
            return new AliasAvailability(alias, false, problem.get().name());
        }
        return cardRepository.existsByAlias(alias)
                ? new AliasAvailability(alias, false, "TAKEN")
                : new AliasAvailability(alias, true, null);
    }

    @Transactional
    public DigitalCard publish(UUID cardId) {
        DigitalCard card = requireOwnedCard(cardId);
        requireActiveProfile(card);
        card.publish(DatabaseClock.now());
        return cardRepository.saveAndFlush(card);
    }

    @Transactional
    public DigitalCard suspend(UUID cardId) {
        DigitalCard card = requireOwnedCard(cardId);
        card.suspend(DatabaseClock.now());
        DigitalCard saved = cardRepository.saveAndFlush(card);
        auditLog.record("CARD_SUSPENDED", "CARD", card.getId(), card.getOwnerOrganizationId(),
                AuditLog.details("publicId", card.getPublicId()));
        return saved;
    }

    @Transactional
    public DigitalCard reactivate(UUID cardId) {
        DigitalCard card = requireOwnedCard(cardId);
        requireActiveProfile(card);
        card.reactivate();
        return cardRepository.saveAndFlush(card);
    }

    @Transactional
    public DigitalCard archive(UUID cardId) {
        DigitalCard card = requireOwnedCard(cardId);
        card.archive(DatabaseClock.now());
        DigitalCard saved = cardRepository.saveAndFlush(card);
        auditLog.record("CARD_ARCHIVED", "CARD", card.getId(), card.getOwnerOrganizationId(),
                AuditLog.details("publicId", card.getPublicId()));
        return saved;
    }

    /**
     * Duplique la présentation dans une nouvelle carte en brouillon (nouvelle URL, sans alias, non
     * principale). Possible aussi depuis une carte archivée.
     */
    @Transactional
    public DigitalCard duplicate(UUID cardId) {
        DigitalCard source = requireOwnedCard(cardId);
        requireCompatibleProfile(source, source.getProfileId());
        if (source.isOrganizationOwned()) {
            cardRepository.lockOwner(source.getOwnerOrganizationId());
            requireOrganizationQuota(source.getOwnerOrganizationId());
        } else {
            cardRepository.lockOwner(source.getOwnerUserId());
            requireQuota(source.getOwnerUserId());
        }
        return cardRepository.saveAndFlush(source.duplicate(uniquePublicId(), copyLabel(source.getLabel())));
    }

    /**
     * Le verrou est pris avant de lire la carte, pour travailler sur un état à jour même en cas de
     * désignations concurrentes.
     */
    @Transactional
    public DigitalCard makePrimary(UUID cardId) {
        TenantContext context = authorizationService.personalContext();
        cardRepository.lockOwner(context.userId());
        DigitalCard card = requireOwnedCard(cardId);
        card.requireNotArchived();
        if (card.isOrganizationOwned()) {
            card.markPrimary(true);
        }
        if (card.isPrimary()) {
            return card;
        }
        cardRepository.findByOwnerUserIdAndPrimaryTrue(card.getOwnerUserId()).ifPresent(current -> {
            current.markPrimary(false);
            cardRepository.saveAndFlush(current);
        });
        card.markPrimary(true);
        return cardRepository.saveAndFlush(card);
    }

    /** Carte gérable par l'utilisateur courant : la sienne, ou une carte d'entreprise qu'il administre. */
    private DigitalCard requireOwnedCard(UUID cardId) {
        return cardAccess.requireManageable(cardId);
    }

    /**
     * Profil utilisable par la carte : un profil personnel du même propriétaire, ou un profil
     * d'entreprise de la même organisation.
     */
    ProfileReference requireCompatibleProfile(DigitalCard card, UUID profileId) {
        return profileDirectory.find(profileId)
                .filter(profile -> card.isOrganizationOwned()
                        ? profile.organizationOwned() && card.getOwnerOrganizationId().equals(profile.organizationId())
                        : card.getOwnerUserId().equals(profile.ownerUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("PROFILE_NOT_FOUND", "Profil introuvable."));
    }

    private ProfileReference requireOwnedProfile(UUID profileId, UUID userId) {
        return profileDirectory.find(profileId)
                .filter(profile -> userId.equals(profile.ownerUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("PROFILE_NOT_FOUND", "Profil introuvable."));
    }

    private void requireActiveProfile(DigitalCard card) {
        if (!requireCompatibleProfile(card, card.getProfileId()).active()) {
            throw profileInactive();
        }
    }

    private void requireQuota(UUID userId) {
        int maxCards = quotaPolicy.maxCards(userId);
        if (cardRepository.countByOwnerUserIdAndStatusNot(userId, CardStatus.ARCHIVED) >= maxCards) {
            throw new BusinessRuleException("CARD_QUOTA_EXCEEDED",
                    "Vous avez atteint le nombre maximal de cartes de votre offre (" + maxCards + ").");
        }
    }

    /** À appeler sous le verrou {@code lockOwner(organizationId)}. */
    void requireOrganizationQuota(UUID organizationId) {
        int maxCards = quotaPolicy.maxOrganizationCards(organizationId);
        if (cardRepository.countByOwnerOrganizationIdAndStatusNot(organizationId, CardStatus.ARCHIVED) >= maxCards) {
            throw new BusinessRuleException("CARD_QUOTA_EXCEEDED",
                    "L'organisation a atteint le nombre maximal de cartes de son offre (" + maxCards + ").");
        }
    }

    /** Verrou transactionnel du propriétaire (utilisateur ou organisation) : sérialise les créations. */
    void lockOwner(UUID ownerId) {
        cardRepository.lockOwner(ownerId);
    }

    String reserveAlias(String alias) {
        PublicSlugs.check(alias).ifPresent(problem -> {
            throw problem == PublicSlugs.Problem.RESERVED
                    ? new BusinessRuleException("ALIAS_RESERVED", "Cet alias est réservé.")
                    : new BusinessRuleException("ALIAS_INVALID", "Alias invalide.");
        });
        if (cardRepository.existsByAlias(alias)) {
            throw new ConflictException("ALIAS_ALREADY_USED", "Cet alias est déjà utilisé.");
        }
        return alias;
    }

    String uniquePublicId() {
        for (int attempt = 0; attempt < MAX_PUBLIC_ID_ATTEMPTS; attempt++) {
            String candidate = PublicIds.generate();
            if (!cardRepository.existsByPublicId(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique card public id");
    }

    private static String copyLabel(String label) {
        String base = label.length() + COPY_SUFFIX.length() > MAX_LABEL_LENGTH
                ? label.substring(0, MAX_LABEL_LENGTH - COPY_SUFFIX.length())
                : label;
        return base + COPY_SUFFIX;
    }

    private static BusinessRuleException profileInactive() {
        return new BusinessRuleException("PROFILE_INACTIVE",
                "Le profil associé est désactivé : activez-le avant de publier la carte.");
    }
}
