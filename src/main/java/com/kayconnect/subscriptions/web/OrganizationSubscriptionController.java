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
@RequestMapping("/api/v1/organizations/{organizationId}/subscription")
@Tag(name = "Abonnements")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission BILLING_MANAGE requise (propriétaires)")
@ApiResponse(responseCode = "404", description = "Organisation introuvable ou inaccessible")
public class OrganizationSubscriptionController {

    private final SubscriptionService subscriptionService;

    OrganizationSubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping
    @Operation(summary = "Offre de l'organisation", description = "Offre en vigueur, limites, sièges occupés et commande en attente.")
    SubscriptionResponse get(@PathVariable UUID organizationId) {
        return SubscriptionResponse.from(subscriptionService.overview(organizationId));
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Commander une offre d'organisation",
            description = "Offre par siège : le nombre de sièges couvre au moins les membres actifs et invitations en attente.")
    @ApiResponse(responseCode = "422", description = "Offre non commandable, sièges manquants ou insuffisants")
    PaymentResponse checkout(@PathVariable UUID organizationId, @Valid @RequestBody CheckoutRequest request) {
        return PaymentResponse.from(subscriptionService.checkout(organizationId, request.planCode(),
                request.billingPeriod(), request.seats(), request.paymentProvider()));
    }

    @PostMapping("/trial")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Démarrer l'essai gratuit d'une offre d'organisation",
            description = "Une seule fois, avant tout abonnement ; offre par siège : sièges couvrant l'existant.")
    SubscriptionResponse startTrial(@PathVariable UUID organizationId, @Valid @RequestBody TrialRequest request) {
        return SubscriptionResponse.from(subscriptionService.startTrial(organizationId, request.planCode(),
                request.seats()));
    }

    @GetMapping("/payments")
    @Operation(summary = "Commandes et paiements de l'organisation")
    PageResponse<PaymentResponse> payments(@PathVariable UUID organizationId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(subscriptionService.payments(organizationId, pageable), PaymentResponse::from);
    }

    @PostMapping("/payments/{paymentId}/cancel")
    @Operation(summary = "Annuler la commande en attente")
    PaymentResponse cancelPayment(@PathVariable UUID organizationId, @PathVariable UUID paymentId) {
        return PaymentResponse.from(subscriptionService.cancelPayment(organizationId, paymentId));
    }

    @PostMapping("/cancel")
    @Operation(summary = "Résilier à l'échéance")
    SubscriptionResponse cancel(@PathVariable UUID organizationId) {
        return SubscriptionResponse.from(subscriptionService.cancel(organizationId));
    }

    @PostMapping("/resume")
    @Operation(summary = "Annuler la résiliation")
    SubscriptionResponse resume(@PathVariable UUID organizationId) {
        return SubscriptionResponse.from(subscriptionService.resume(organizationId));
    }
}
