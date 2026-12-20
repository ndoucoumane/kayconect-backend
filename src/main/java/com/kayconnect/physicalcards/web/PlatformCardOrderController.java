package com.kayconnect.physicalcards.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.physicalcards.application.CardOrderAdminService;
import com.kayconnect.physicalcards.domain.CardOrderStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/platform/card-orders")
@Tag(name = "Administration — cartes physiques")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformCardOrderController {

    private final CardOrderAdminService adminService;

    PlatformCardOrderController(CardOrderAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    @Operation(summary = "Rechercher des commandes", description = "Par statut enregistré et/ou référence.")
    PageResponse<CardOrderResponse> search(@RequestParam(required = false) CardOrderStatus status,
            @RequestParam(required = false) String reference,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(adminService.search(status, reference, pageable),
                CardOrderResponse::summaryForAdministration);
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Détail d'une commande")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    CardOrderResponse get(@PathVariable UUID orderId) {
        return CardOrderResponse.detailForAdministration(adminService.get(orderId));
    }

    @PostMapping("/{orderId}/confirm-payment")
    @Operation(summary = "Confirmer la réception d'un règlement", description = "La commande est payée et facturée ; "
            + "un exemplaire (carte physique) est créé par support commandé.")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    @ApiResponse(responseCode = "422", description = "Commande déjà réglée, annulée ou expirée")
    CardOrderResponse confirmPayment(@PathVariable UUID orderId,
            @Valid @RequestBody(required = false) ConfirmOrderPaymentRequest request) {
        return CardOrderResponse.detailForAdministration(adminService.confirmPayment(orderId,
                request == null ? null : request.providerReference()));
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Annuler une commande non réglée", description = "Les supports réservés sont rendus au stock.")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    @ApiResponse(responseCode = "422", description = "Commande déjà réglée, annulée ou expirée")
    CardOrderResponse cancel(@PathVariable UUID orderId, @Valid @RequestBody(required = false) CancelOrderRequest request) {
        return CardOrderResponse.detailForAdministration(adminService.cancel(orderId,
                request == null ? null : request.reason()));
    }

    @PostMapping("/{orderId}/refund")
    @Operation(summary = "Rembourser une commande réglée", description = "Avant fabrication (statut PAID) : avoir sur la "
            + "facture, supports rendus au stock, exemplaires annulés, client prévenu.")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    @ApiResponse(responseCode = "422", description = "Commande non réglée ou déjà en fabrication")
    CardOrderResponse refund(@PathVariable UUID orderId, @Valid @RequestBody(required = false) RefundOrderRequest request) {
        return CardOrderResponse.detailForAdministration(adminService.refund(orderId,
                request == null ? null : request.refundReference(), request == null ? null : request.reason()));
    }

    @PostMapping("/{orderId}/status")
    @Operation(summary = "Faire progresser une commande réglée", description = "PAID → IN_PRODUCTION → SHIPPED "
            + "(livraison, transporteur requis) ou READY_FOR_PICKUP (retrait) → DELIVERED. Le client est prévenu par "
            + "email de l'expédition ou de la mise à disposition.")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    @ApiResponse(responseCode = "422", description = "Transition invalide ou transporteur manquant")
    CardOrderResponse advance(@PathVariable UUID orderId, @Valid @RequestBody AdvanceOrderRequest request) {
        return CardOrderResponse.detailForAdministration(adminService.advance(orderId, request.status(),
                request.carrier(), request.trackingNumber(), request.note()));
    }
}
