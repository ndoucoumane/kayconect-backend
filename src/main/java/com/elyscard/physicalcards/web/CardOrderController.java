package com.elyscard.physicalcards.web;

import com.elyscard.common.web.PageResponse;
import com.elyscard.physicalcards.application.CardOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/card-orders")
@Tag(name = "Cartes physiques")
@ApiResponse(responseCode = "401", description = "Non authentifié")
public class CardOrderController {

    private final CardOrderService orderService;

    CardOrderController(CardOrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Commander des cartes physiques", description = "Réglée d'avance : la commande réserve les "
            + "supports et renvoie les consignes de règlement (valables 7 jours). Chaque ligne lie les exemplaires à "
            + "une carte numérique du client. Avec organizationId : commande de l'organisation (BILLING_MANAGE).")
    @ApiResponse(responseCode = "403", description = "Permission BILLING_MANAGE requise")
    @ApiResponse(responseCode = "404", description = "Carte numérique, organisation ou prestataire introuvable")
    @ApiResponse(responseCode = "422", description = "Support non proposé ou en rupture, zone non desservie, adresse "
            + "incomplète, carte archivée")
    CardOrderResponse place(@Valid @RequestBody CardOrderRequest request) {
        return CardOrderResponse.detail(orderService.place(request.toCommand()));
    }

    @GetMapping("/included-cards")
    @Operation(summary = "Cartes incluses à commander", description = "Cartes physiques offertes par le paiement "
            + "d'une offre (Basic, Pro, Elite) et pas encore commandées. Avec organizationId : celles de "
            + "l'organisation (BILLING_MANAGE).")
    @ApiResponse(responseCode = "403", description = "Permission BILLING_MANAGE requise")
    List<IncludedCardResponse> includedCards(
            @Parameter(description = "Organisation cliente") @RequestParam(required = false) UUID organizationId) {
        return orderService.includedCards(organizationId).stream().map(IncludedCardResponse::from).toList();
    }

    @PostMapping("/included-cards/{grantId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Commander une carte incluse", description = "Un exemplaire du support offert, livraison "
            + "offerte : la commande est réglée aussitôt et part en fabrication.")
    @ApiResponse(responseCode = "404", description = "Carte incluse, carte numérique ou organisation introuvable")
    @ApiResponse(responseCode = "422", description = "Carte déjà commandée, support en rupture, zone non desservie, "
            + "adresse incomplète, carte archivée")
    CardOrderResponse placeIncluded(@PathVariable UUID grantId, @Valid @RequestBody IncludedCardOrderRequest request) {
        return CardOrderResponse.detail(orderService.placeIncluded(grantId, request.toCommand()));
    }

    @GetMapping
    @Operation(summary = "Lister mes commandes", description = "Résumés, plus récentes d'abord. Avec organizationId : "
            + "celles de l'organisation (BILLING_MANAGE).")
    @ApiResponse(responseCode = "403", description = "Permission BILLING_MANAGE requise")
    PageResponse<CardOrderResponse> list(
            @Parameter(description = "Organisation cliente") @RequestParam(required = false) UUID organizationId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(orderService.list(organizationId, pageable), CardOrderResponse::summary);
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Détail et suivi d'une commande", description = "Lignes, adresse, suivi, facture et exemplaires.")
    @ApiResponse(responseCode = "404", description = "Commande introuvable ou inaccessible")
    CardOrderResponse get(@PathVariable UUID orderId) {
        return CardOrderResponse.detail(orderService.get(orderId));
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Annuler une commande non réglée", description = "Les supports réservés sont rendus au stock.")
    @ApiResponse(responseCode = "404", description = "Commande introuvable ou inaccessible")
    @ApiResponse(responseCode = "422", description = "Commande déjà réglée, annulée ou expirée")
    CardOrderResponse cancel(@PathVariable UUID orderId) {
        return CardOrderResponse.detail(orderService.cancel(orderId));
    }
}
