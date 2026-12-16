package com.kayconect.cards.web;

import com.kayconect.cards.application.PublicCardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/cards")
@SecurityRequirements
@Tag(name = "Accès public", description = "Résolution publique des cartes (sans authentification)")
@ApiResponse(responseCode = "404", description = "Carte inconnue, en brouillon, suspendue, archivée ou profil désactivé")
public class PublicCardController {

    private final PublicCardService publicCardService;

    PublicCardController(PublicCardService publicCardService) {
        this.publicCardService = publicCardService;
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Résoudre une carte par son identifiant public")
    @ApiResponse(responseCode = "200", description = "Carte active")
    PublicCardResponse byPublicId(@PathVariable String publicId) {
        return PublicCardResponse.from(publicCardService.byPublicId(publicId));
    }

    @GetMapping("/alias/{alias}")
    @Operation(summary = "Résoudre une carte par son alias")
    @ApiResponse(responseCode = "200", description = "Carte active")
    PublicCardResponse byAlias(@PathVariable String alias) {
        return PublicCardResponse.from(publicCardService.byAlias(alias));
    }
}
