package com.kayconnect.cards.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.domain.DigitalCard;
import com.kayconnect.cards.infrastructure.CardRepository;
import com.kayconnect.common.persistence.DatabaseClock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Modération des cartes par la plateforme (SUPER_ADMIN) : recherche, suspension pour abus (la carte
 * n'est plus publiée et son propriétaire ne peut pas la réactiver), levée de la suspension. Audité.
 */
@Service
@Transactional(readOnly = true)
public class PlatformCardService {

    private final CardRepository cardRepository;
    private final AuthorizationService authorizationService;
    private final AuditLog auditLog;

    PlatformCardService(CardRepository cardRepository, AuthorizationService authorizationService, AuditLog auditLog) {
        this.cardRepository = cardRepository;
        this.authorizationService = authorizationService;
        this.auditLog = auditLog;
    }

    /**
     * @param query identifiant public ou alias exact
     */
    public Page<DigitalCard> search(String query, CardStatus status, UUID ownerUserId, UUID organizationId,
            Pageable pageable) {
        authorizationService.platformContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return cardRepository.searchPlatform(query == null || query.isBlank() ? null : query.strip(), status,
                ownerUserId, organizationId, sorted);
    }

    @Transactional
    public DigitalCard suspend(UUID cardId, String reason) {
        authorizationService.platformContext();
        DigitalCard card = require(cardId);
        card.suspendByPlatform(DatabaseClock.now());
        return audited(cardRepository.saveAndFlush(card), "PLATFORM_CARD_SUSPENDED", reason);
    }

    @Transactional
    public DigitalCard liftSuspension(UUID cardId, String reason) {
        authorizationService.platformContext();
        DigitalCard card = require(cardId);
        card.liftPlatformSuspension();
        return audited(cardRepository.saveAndFlush(card), "PLATFORM_CARD_REACTIVATED", reason);
    }

    private DigitalCard audited(DigitalCard card, String action, String reason) {
        auditLog.record(action, "CARD", card.getId(), card.getOwnerOrganizationId(), AuditLog.details("publicId",
                card.getPublicId(), "ownerUserId", card.getOwnerUserId(), "reason", reason));
        return card;
    }

    private DigitalCard require(UUID cardId) {
        return cardRepository.findById(cardId).orElseThrow(CardAccess::notFound);
    }
}
