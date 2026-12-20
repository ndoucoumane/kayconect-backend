package com.kayconnect.cards.web;

import com.kayconnect.cards.application.CardUrls;
import com.kayconnect.cards.application.OrganizationCardService;
import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/cards")
@Tag(name = "Cartes d'entreprise",
        description = "Propriété de l'organisation (ORGANIZATION_CARDS_MANAGE). Cycle de vie, alias, QR et "
                + "statistiques : endpoints communs /api/v1/cards/{id}.")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission insuffisante")
@ApiResponse(responseCode = "404", description = "Organisation, carte, profil ou membre introuvable")
public class OrganizationCardController {

    private final OrganizationCardService organizationCardService;
    private final CardUrls cardUrls;

    OrganizationCardController(OrganizationCardService organizationCardService, CardUrls cardUrls) {
        this.organizationCardService = organizationCardService;
        this.cardUrls = cardUrls;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer une carte d'entreprise", description = "En brouillon, sur un profil d'entreprise.")
    @ApiResponse(responseCode = "409", description = "Alias déjà utilisé")
    CardResponse create(@PathVariable UUID organizationId, @Valid @RequestBody CreateOrganizationCardRequest request) {
        return CardResponse.from(organizationCardService.create(organizationId, request.profileId(), request.label(),
                request.headline(), request.alias(), request.holderMembershipId()), cardUrls);
    }

    @GetMapping
    @Operation(summary = "Lister les cartes de l'entreprise", description = "Filtres : statut, titulaire.")
    PageResponse<CardResponse> list(
            @PathVariable UUID organizationId,
            @RequestParam(required = false) CardStatus status,
            @RequestParam(required = false) UUID holderUserId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(organizationCardService.list(organizationId, status, holderUserId, pageable),
                card -> CardResponse.from(card, cardUrls));
    }

    @PutMapping("/{cardId}/holder")
    @Operation(summary = "Attribuer ou réattribuer la carte", description = "À un collaborateur actif ; l'URL ne change pas.")
    @ApiResponse(responseCode = "422", description = "Carte archivée")
    CardResponse assign(@PathVariable UUID organizationId, @PathVariable UUID cardId,
            @Valid @RequestBody AssignCardRequest request) {
        return CardResponse.from(organizationCardService.assign(organizationId, cardId, request.membershipId()), cardUrls);
    }

    @DeleteMapping("/{cardId}/holder")
    @Operation(summary = "Retirer la carte à son titulaire")
    CardResponse release(@PathVariable UUID organizationId, @PathVariable UUID cardId) {
        return CardResponse.from(organizationCardService.release(organizationId, cardId), cardUrls);
    }
}
