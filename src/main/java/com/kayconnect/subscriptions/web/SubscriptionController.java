package com.kayconnect.subscriptions.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.subscriptions.application.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/subscriptions/me")
@Tag(name = "Abonnements", description = "Offres personnelles et d'organisation, commandes et paiements")
@ApiResponse(responseCode = "401", description = "Non authentifié")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping
    @Operation(summary = "Mon offre", description = "Offre en vigueur, limites, consommation et commande en attente.")
    SubscriptionResponse get() {
        return SubscriptionResponse.from(subscriptionService.overview(null));
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Commander une offre personnelle",
            description = "Souscription, renouvellement anticipé ou changement d'offre. Renvoie la commande et ses "
                    + "consignes de règlement ; remplace une commande encore en attente.")
    @ApiResponse(responseCode = "404", description = "Offre introuvable")
    @ApiResponse(responseCode = "422", description = "Offre gratuite ou indisponible")
    PaymentResponse checkout(@Valid @RequestBody CheckoutRequest request) {
        return PaymentResponse.from(subscriptionService.checkout(null, request.planCode(), request.billingPeriod(),
                request.seats(), request.paymentProvider()));
    }

    @PostMapping("/trial")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Démarrer l'essai gratuit d'une offre personnelle",
            description = "Une seule fois, avant tout abonnement ; prend fin à l'échéance sauf paiement.")
    @ApiResponse(responseCode = "422", description = "Offre sans essai, ou essai déjà utilisé")
    SubscriptionResponse startTrial(@Valid @RequestBody TrialRequest request) {
        return SubscriptionResponse.from(subscriptionService.startTrial(null, request.planCode(), request.seats()));
    }

    @GetMapping("/payments")
    @Operation(summary = "Mes commandes et paiements", description = "Du plus récent au plus ancien.")
    PageResponse<PaymentResponse> payments(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(subscriptionService.payments(null, pageable), PaymentResponse::from);
    }

    @PostMapping("/payments/{paymentId}/cancel")
    @Operation(summary = "Annuler ma commande en attente")
    @ApiResponse(responseCode = "422", description = "Commande déjà réglée, annulée ou expirée")
    PaymentResponse cancelPayment(@PathVariable UUID paymentId) {
        return PaymentResponse.from(subscriptionService.cancelPayment(null, paymentId));
    }

    @PostMapping("/cancel")
    @Operation(summary = "Résilier à l'échéance", description = "L'offre reste active jusqu'à la fin de la période payée.")
    @ApiResponse(responseCode = "422", description = "Aucun abonnement en cours")
    SubscriptionResponse cancel() {
        return SubscriptionResponse.from(subscriptionService.cancel(null));
    }

    @PostMapping("/resume")
    @Operation(summary = "Annuler la résiliation")
    SubscriptionResponse resume() {
        return SubscriptionResponse.from(subscriptionService.resume(null));
    }
}
