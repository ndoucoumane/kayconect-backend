package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.application.CardCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public")
@Tag(name = "Cartes physiques", description = "Catalogue des supports, commandes, suivi et exemplaires")
public class CardCatalogController {

    private final CardCatalogService catalogService;

    CardCatalogController(CardCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/card-products")
    @Operation(summary = "Supports proposés", description = "Public. Matière, technologie, prix TTC et disponibilité.")
    List<CardProductResponse> products() {
        return catalogService.availableProducts().stream().map(CardProductResponse::forCatalog).toList();
    }

    @GetMapping("/delivery-zones")
    @Operation(summary = "Zones de livraison desservies", description = "Public. Forfait par zone ; le retrait est gratuit.")
    List<DeliveryZoneResponse> deliveryZones() {
        return catalogService.availableZones().stream().map(DeliveryZoneResponse::forCatalog).toList();
    }
}
