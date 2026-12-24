package com.elyscard.physicalcards.web;

import com.elyscard.physicalcards.application.CardCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform")
@Tag(name = "Administration — cartes physiques", description = "Catalogue, zones et commandes (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration ElysCard")
public class PlatformCardCatalogController {

    private final CardCatalogService catalogService;

    PlatformCardCatalogController(CardCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/card-products")
    @Operation(summary = "Tous les supports", description = "Y compris ceux qui ne sont plus proposés.")
    List<CardProductResponse> products() {
        return catalogService.allProducts().stream().map(CardProductResponse::forAdministration).toList();
    }

    @PostMapping("/card-products")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter un support", description = "Stock initial nul : à réapprovisionner.")
    @ApiResponse(responseCode = "409", description = "Code déjà utilisé")
    CardProductResponse createProduct(@Valid @RequestBody CardProductRequest request) {
        return CardProductResponse.forAdministration(catalogService.createProduct(request.code(), request.material(),
                request.technology(), request.settings().toSettings()));
    }

    @PutMapping("/card-products/{code}")
    @Operation(summary = "Modifier un support", description = "Libellés, prix et disponibilité ; les commandes passées "
            + "gardent leur prix.")
    @ApiResponse(responseCode = "404", description = "Support introuvable")
    CardProductResponse updateProduct(@PathVariable String code, @Valid @RequestBody CardProductSettingsRequest request) {
        return CardProductResponse.forAdministration(catalogService.updateProduct(code, request.toSettings()));
    }

    @GetMapping("/delivery-zones")
    @Operation(summary = "Toutes les zones de livraison")
    List<DeliveryZoneResponse> zones() {
        return catalogService.allZones().stream().map(DeliveryZoneResponse::forAdministration).toList();
    }

    @PostMapping("/delivery-zones")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter une zone de livraison")
    @ApiResponse(responseCode = "409", description = "Code déjà utilisé")
    DeliveryZoneResponse createZone(@Valid @RequestBody DeliveryZoneRequest request) {
        return DeliveryZoneResponse.forAdministration(catalogService.createZone(request.code(),
                request.settings().toSettings()));
    }

    @PutMapping("/delivery-zones/{code}")
    @Operation(summary = "Modifier une zone de livraison", description = "Les commandes passées gardent leur forfait.")
    @ApiResponse(responseCode = "404", description = "Zone introuvable")
    DeliveryZoneResponse updateZone(@PathVariable String code, @Valid @RequestBody DeliveryZoneSettingsRequest request) {
        return DeliveryZoneResponse.forAdministration(catalogService.updateZone(code, request.toSettings()));
    }
}
