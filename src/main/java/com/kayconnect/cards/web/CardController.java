package com.kayconnect.cards.web;

import com.kayconnect.cards.application.CardService;
import com.kayconnect.cards.application.CardUrls;
import com.kayconnect.cards.application.OrganizationCardService;
import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.domain.DigitalCard;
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
@RequestMapping("/api/v1/cards")
@Tag(name = "Cartes numériques",
        description = "Cartes personnelles de l'utilisateur, et cartes d'entreprise pour leurs administrateurs")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Compte non actif")
public class CardController {

    private final CardService cardService;
    private final OrganizationCardService organizationCardService;
    private final CardUrls cardUrls;

    CardController(CardService cardService, OrganizationCardService organizationCardService, CardUrls cardUrls) {
        this.cardService = cardService;
        this.organizationCardService = organizationCardService;
        this.cardUrls = cardUrls;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer une carte", description = "En brouillon. La première carte devient la carte principale.")
    @ApiResponse(responseCode = "201", description = "Carte créée")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @ApiResponse(responseCode = "409", description = "Alias déjà utilisé")
    @ApiResponse(responseCode = "422", description = "Quota atteint, alias invalide ou réservé")
    CardResponse create(@Valid @RequestBody CreateCardRequest request) {
        return respond(cardService.create(request.profileId(), request.label(), request.headline(), request.alias()));
    }

    @GetMapping
    @Operation(summary = "Lister mes cartes", description = "La carte principale en premier, puis par date de création.")
    PageResponse<CardResponse> list(
            @RequestParam(required = false) CardStatus status,
            @RequestParam(required = false) UUID profileId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(cardService.list(status, profileId, pageable), this::respond);
    }

    @GetMapping("/assigned")
    @Operation(summary = "Cartes d'entreprise qui me sont attribuées", description = "Consultation ; gérées par l'organisation.")
    PageResponse<CardResponse> assigned(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(organizationCardService.assignedToMe(pageable), this::respond);
    }

    @GetMapping("/alias-availability")
    @Operation(summary = "Vérifier la disponibilité d'un alias")
    AliasAvailabilityResponse aliasAvailability(@RequestParam String alias) {
        return AliasAvailabilityResponse.from(cardService.checkAlias(alias));
    }

    @GetMapping("/{cardId}")
    @Operation(summary = "Consulter une carte")
    @ApiResponse(responseCode = "404", description = "Carte introuvable")
    CardResponse get(@PathVariable UUID cardId) {
        return respond(cardService.get(cardId));
    }

    @PutMapping("/{cardId}")
    @Operation(summary = "Modifier la présentation", description = "L'URL publique reste inchangée, même en changeant de profil.")
    @ApiResponse(responseCode = "422", description = "Carte archivée ou profil désactivé pour une carte active")
    CardResponse update(@PathVariable UUID cardId, @Valid @RequestBody UpdateCardRequest request) {
        return respond(cardService.update(cardId, request.profileId(), request.label(), request.headline()));
    }

    @PutMapping("/{cardId}/alias")
    @Operation(summary = "Définir ou changer l'alias")
    @ApiResponse(responseCode = "409", description = "Alias déjà utilisé")
    @ApiResponse(responseCode = "422", description = "Alias invalide ou réservé, ou carte archivée")
    CardResponse changeAlias(@PathVariable UUID cardId, @Valid @RequestBody AliasRequest request) {
        return respond(cardService.changeAlias(cardId, request.alias()));
    }

    @DeleteMapping("/{cardId}/alias")
    @Operation(summary = "Retirer l'alias")
    CardResponse removeAlias(@PathVariable UUID cardId) {
        return respond(cardService.removeAlias(cardId));
    }

    @PostMapping("/{cardId}/publish")
    @Operation(summary = "Publier (DRAFT → ACTIVE)", description = "Le profil associé doit être actif.")
    @ApiResponse(responseCode = "422", description = "Transition impossible ou profil désactivé")
    CardResponse publish(@PathVariable UUID cardId) {
        return respond(cardService.publish(cardId));
    }

    @PostMapping("/{cardId}/suspend")
    @Operation(summary = "Suspendre (ACTIVE → SUSPENDED)", description = "La carte n'est plus accessible publiquement.")
    @ApiResponse(responseCode = "422", description = "Transition impossible")
    CardResponse suspend(@PathVariable UUID cardId) {
        return respond(cardService.suspend(cardId));
    }

    @PostMapping("/{cardId}/reactivate")
    @Operation(summary = "Réactiver (SUSPENDED → ACTIVE)", description = "Le profil associé doit être actif.")
    @ApiResponse(responseCode = "422", description = "Transition impossible ou profil désactivé")
    CardResponse reactivate(@PathVariable UUID cardId) {
        return respond(cardService.reactivate(cardId));
    }

    @PostMapping("/{cardId}/archive")
    @Operation(summary = "Archiver définitivement", description = "Irréversible : l'URL ne sera plus jamais active, l'alias est libéré.")
    @ApiResponse(responseCode = "422", description = "Carte déjà archivée")
    CardResponse archive(@PathVariable UUID cardId) {
        return respond(cardService.archive(cardId));
    }

    @PostMapping("/{cardId}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Dupliquer", description = "Nouvelle carte en brouillon, avec une nouvelle URL publique.")
    @ApiResponse(responseCode = "422", description = "Quota atteint")
    CardResponse duplicate(@PathVariable UUID cardId) {
        return respond(cardService.duplicate(cardId));
    }

    @PostMapping("/{cardId}/make-primary")
    @Operation(summary = "Définir comme carte principale")
    @ApiResponse(responseCode = "422", description = "Carte archivée")
    CardResponse makePrimary(@PathVariable UUID cardId) {
        return respond(cardService.makePrimary(cardId));
    }

    private CardResponse respond(DigitalCard card) {
        return CardResponse.from(card, cardUrls);
    }
}
