package com.kayconnect.physicalcards.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.physicalcards.application.CardCatalogService;
import com.kayconnect.physicalcards.application.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
@Tag(name = "Administration — cartes physiques", description = "Catalogue, stock, zones et commandes (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformCardCatalogController {

    private final CardCatalogService catalogService;
    private final StockService stockService;

    PlatformCardCatalogController(CardCatalogService catalogService, StockService stockService) {
        this.catalogService = catalogService;
        this.stockService = stockService;
    }

    @GetMapping("/card-products")
    @Operation(summary = "Tous les supports", description = "Avec leur stock, y compris ceux qui ne sont plus proposés.")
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

    @PostMapping("/card-products/{code}/stock-movements")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Réapprovisionner ou corriger le stock")
    @ApiResponse(responseCode = "404", description = "Support introuvable")
    @ApiResponse(responseCode = "422", description = "Mouvement invalide ou stock rendu négatif")
    StockMovementResponse recordMovement(@PathVariable String code, @Valid @RequestBody StockMovementRequest request) {
        return StockMovementResponse.from(stockService.record(code, request.kind(), request.quantity(),
                request.note() == null || request.note().isBlank() ? null : request.note().strip()));
    }

    @GetMapping("/card-products/{code}/stock-movements")
    @Operation(summary = "Historique du stock", description = "Plus récents d'abord : entrées, ajustements, "
            + "réservations et libérations par les commandes.")
    @ApiResponse(responseCode = "404", description = "Support introuvable")
    PageResponse<StockMovementResponse> movements(@PathVariable String code,
            @ParameterObject @PageableDefault(size = 50) Pageable pageable) {
        return PageResponse.from(stockService.movements(code, pageable), StockMovementResponse::from);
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
