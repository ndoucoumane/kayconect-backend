package com.kayconnect.design.web;

import com.kayconnect.design.application.CardDesignService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cards/{cardId}/design")
@Tag(name = "Design Studio")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "404", description = "Carte ou modèle introuvable")
public class CardDesignController {

    private final CardDesignService cardDesignService;

    CardDesignController(CardDesignService cardDesignService) {
        this.cardDesignService = cardDesignService;
    }

    @GetMapping
    @Operation(summary = "Design de la carte", description = "Modèle, version, personnalisations et design effectif.")
    CardDesignResponse get(@PathVariable UUID cardId) {
        return CardDesignResponse.from(cardDesignService.get(cardId));
    }

    @PutMapping
    @Operation(summary = "Choisir un modèle et personnaliser")
    @ApiResponse(responseCode = "422", description = "Design invalide, modèle indisponible ou premium, carte archivée")
    CardDesignResponse apply(@PathVariable UUID cardId, @Valid @RequestBody CardDesignRequest request) {
        return CardDesignResponse.from(
                cardDesignService.apply(cardId, request.templateKey(), request.overrides(), request.upgradeToLatest()));
    }

    @DeleteMapping
    @Operation(summary = "Revenir au modèle par défaut")
    CardDesignResponse reset(@PathVariable UUID cardId) {
        return CardDesignResponse.from(cardDesignService.reset(cardId));
    }
}
