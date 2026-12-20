package com.kayconnect.cards.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.domain.DigitalCard;
import com.kayconnect.cards.infrastructure.CardRepository;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.memberships.MembershipService;
import com.kayconnect.memberships.MembershipView;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cartes d'entreprise (permission {@link Permission#ORGANIZATION_CARDS_MANAGE}) : propriété de
 * l'organisation, attribuées à un collaborateur actif et réaffectables sans changer d'URL. Leur
 * cycle de vie (publication, suspension...) passe par les opérations communes de {@link CardService}.
 * Leur nombre est limité par l'offre de l'organisation.
 */
@Service
@Transactional(readOnly = true)
public class OrganizationCardService {

    private static final Sort CREATION_ORDER = Sort.by("createdAt", "id");

    private final CardRepository cardRepository;
    private final CardService cardService;
    private final AuthorizationService authorizationService;
    private final MembershipService membershipService;
    private final CardAssignmentNotifications notifications;

    OrganizationCardService(CardRepository cardRepository, CardService cardService,
            AuthorizationService authorizationService, MembershipService membershipService,
            CardAssignmentNotifications notifications) {
        this.notifications = notifications;
        this.cardRepository = cardRepository;
        this.cardService = cardService;
        this.authorizationService = authorizationService;
        this.membershipService = membershipService;
    }

    /**
     * Crée une carte d'entreprise en brouillon sur un profil d'entreprise de la même organisation,
     * éventuellement attribuée directement à un collaborateur.
     */
    @Transactional
    public DigitalCard create(UUID organizationId, UUID profileId, String label, String headline, String alias,
            UUID holderMembershipId) {
        UUID actorId = authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_CARDS_MANAGE).userId();
        cardService.lockOwner(organizationId);
        cardService.requireOrganizationQuota(organizationId);
        DigitalCard card = DigitalCard.ofOrganization(organizationId, profileId, cardService.uniquePublicId(), label, headline);
        cardService.requireCompatibleProfile(card, profileId);
        if (alias != null) {
            card.changeAlias(cardService.reserveAlias(alias));
        }
        if (holderMembershipId != null) {
            card.assignHolder(requireActiveMember(organizationId, holderMembershipId).userId());
        }
        DigitalCard saved = cardRepository.saveAndFlush(card);
        notifications.assigned(saved, actorId);
        return saved;
    }

    public Page<DigitalCard> list(UUID organizationId, CardStatus status, UUID holderUserId, Pageable pageable) {
        authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_CARDS_MANAGE);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), CREATION_ORDER);
        return cardRepository.searchOrganization(organizationId, status, holderUserId, sorted);
    }

    /** Attribue (ou réattribue) la carte à un collaborateur actif ; l'URL publique ne change pas. */
    @Transactional
    public DigitalCard assign(UUID organizationId, UUID cardId, UUID membershipId) {
        DigitalCard card = requireOrganizationCard(organizationId, cardId);
        UUID previousHolder = card.getHolderUserId();
        card.assignHolder(requireActiveMember(organizationId, membershipId).userId());
        DigitalCard saved = cardRepository.saveAndFlush(card);
        if (!saved.getHolderUserId().equals(previousHolder)) {
            notifications.assigned(saved, authorizationService.personalContext().userId());
        }
        return saved;
    }

    @Transactional
    public DigitalCard release(UUID organizationId, UUID cardId) {
        DigitalCard card = requireOrganizationCard(organizationId, cardId);
        card.releaseHolder();
        return cardRepository.saveAndFlush(card);
    }

    /** Cartes d'entreprise attribuées à l'utilisateur courant (consultation). */
    public Page<DigitalCard> assignedToMe(Pageable pageable) {
        UUID userId = authorizationService.personalContext().userId();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), CREATION_ORDER);
        return cardRepository.findByHolderUserId(userId, sorted);
    }

    private DigitalCard requireOrganizationCard(UUID organizationId, UUID cardId) {
        authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_CARDS_MANAGE);
        return cardRepository.findById(cardId)
                .filter(card -> organizationId.equals(card.getOwnerOrganizationId()))
                .orElseThrow(CardAccess::notFound);
    }

    private MembershipView requireActiveMember(UUID organizationId, UUID membershipId) {
        return membershipService.findActiveMembership(organizationId, membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("MEMBERSHIP_NOT_FOUND", "Membre introuvable."));
    }
}
