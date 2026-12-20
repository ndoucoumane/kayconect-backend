package com.kayconnect.cards.web;

import com.kayconnect.cards.application.CardUrls;
import com.kayconnect.cards.application.PlatformCardService;
import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/cards")
@Tag(name = "Administration — cartes", description = "Recherche et modération des cartes numériques (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformCardController {

    private final PlatformCardService platformService;
    private final CardUrls cardUrls;

    PlatformCardController(PlatformCardService platformService, CardUrls cardUrls) {
        this.platformService = platformService;
        this.cardUrls = cardUrls;
    }

    public record ModerationRequest(@Schema(description = "Motif, conservé au journal d'audit") @Size(max = 300)
            String reason) {
    }

    @GetMapping
    @Operation(summary = "Rechercher des cartes")
    PageResponse<CardResponse> search(
            @Parameter(description = "Identifiant public ou alias exact") @RequestParam(required = false) String query,
            @RequestParam(required = false) CardStatus status, @RequestParam(required = false) UUID ownerUserId,
            @RequestParam(required = false) UUID organizationId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(platformService.search(query, status, ownerUserId, organizationId, pageable),
                card -> CardResponse.from(card, cardUrls));
    }

    @PostMapping("/{cardId}/suspend")
    @Operation(summary = "Suspendre une carte (abus)", description = "La carte n'est plus publiée ; son propriétaire "
            + "ne peut ni la publier ni la réactiver.")
    @ApiResponse(responseCode = "404", description = "Carte introuvable")
    @ApiResponse(responseCode = "422", description = "Carte en brouillon, archivée ou déjà suspendue par la plateforme")
    CardResponse suspend(@PathVariable UUID cardId, @Valid @RequestBody(required = false) ModerationRequest request) {
        return CardResponse.from(platformService.suspend(cardId, request == null ? null : request.reason()), cardUrls);
    }

    @PostMapping("/{cardId}/reactivate")
    @Operation(summary = "Lever la suspension d'une carte", description = "La carte est de nouveau publiée.")
    @ApiResponse(responseCode = "404", description = "Carte introuvable")
    @ApiResponse(responseCode = "422", description = "Carte non suspendue par la plateforme")
    CardResponse reactivate(@PathVariable UUID cardId, @Valid @RequestBody(required = false) ModerationRequest request) {
        return CardResponse.from(platformService.liftSuspension(cardId, request == null ? null : request.reason()),
                cardUrls);
    }
}
