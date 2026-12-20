package com.kayconnect.subscriptions.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.subscriptions.application.PaymentAdminService;
import com.kayconnect.subscriptions.application.PlanCatalogService;
import com.kayconnect.subscriptions.application.PlatformSubscriptionService;
import com.kayconnect.subscriptions.domain.PaymentStatus;
import com.kayconnect.subscriptions.domain.SubscriptionStatus;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform")
@Tag(name = "Administration — abonnements", description = "Offres, abonnements, paiements et remboursements (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformBillingController {

    private final PlanCatalogService catalogService;
    private final PaymentAdminService paymentAdminService;
    private final PlatformSubscriptionService subscriptionService;

    PlatformBillingController(PlanCatalogService catalogService, PaymentAdminService paymentAdminService,
            PlatformSubscriptionService subscriptionService) {
        this.catalogService = catalogService;
        this.paymentAdminService = paymentAdminService;
        this.subscriptionService = subscriptionService;
    }

    @GetMapping("/subscriptions")
    @Operation(summary = "Rechercher des abonnements", description = "Par offre et statut (déduit des dates), "
            + "échéances les plus lointaines d'abord.")
    @ApiResponse(responseCode = "404", description = "Offre inconnue")
    PageResponse<PlatformSubscriptionResponse> subscriptions(@RequestParam(required = false) String planCode,
            @RequestParam(required = false) SubscriptionStatus status,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(subscriptionService.search(planCode, status, pageable),
                PlatformSubscriptionResponse::from);
    }

    @GetMapping("/plans")
    @Operation(summary = "Toutes les offres", description = "Y compris celles qui ne sont plus proposées.")
    List<PlanResponse> plans() {
        return catalogService.listAll().stream().map(PlanResponse::forAdministration).toList();
    }

    @PutMapping("/plans/{code}")
    @Operation(summary = "Modifier une offre", description = "Libellés, limites, tarifs, disponibilité. "
            + "Les limites s'appliquent aussitôt aux abonnés ; les commandes passées gardent leur montant.")
    @ApiResponse(responseCode = "404", description = "Offre introuvable")
    @ApiResponse(responseCode = "422", description = "Tarifs ou sièges incohérents avec le type d'offre")
    PlanResponse updatePlan(@PathVariable String code, @Valid @RequestBody PlanSettingsRequest request) {
        return PlanResponse.forAdministration(catalogService.update(code, request.toSettings()));
    }

    @PostMapping("/organizations/{organizationId}/quotes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Établir un contrat sur devis", description = "Offre ENTERPRISE : prix et limites négociés. "
            + "Crée la commande adressée au propriétaire indiqué ; elle se règle comme toute commande.")
    @ApiResponse(responseCode = "422", description = "Offre non soumise à devis, destinataire non propriétaire, "
            + "sièges insuffisants")
    PaymentResponse createQuote(@PathVariable UUID organizationId, @Valid @RequestBody QuoteRequest request) {
        return PaymentResponse.forAdministration(paymentAdminService.createQuote(organizationId, request.toCommand()));
    }

    @GetMapping("/payments")
    @Operation(summary = "Rechercher des paiements", description = "Par statut enregistré et/ou référence de commande.")
    PageResponse<PaymentResponse> payments(@RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) String reference,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(paymentAdminService.search(status, reference, pageable), PaymentResponse::forAdministration);
    }

    @PostMapping("/payments/{paymentId}/confirm")
    @Operation(summary = "Confirmer la réception d'un règlement", description = "Active ou prolonge l'abonnement.")
    @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    @ApiResponse(responseCode = "422", description = "Commande déjà réglée, annulée ou expirée")
    PaymentResponse confirm(@PathVariable UUID paymentId, @Valid @RequestBody(required = false) ConfirmPaymentRequest request) {
        return PaymentResponse.forAdministration(paymentAdminService.confirm(paymentId,
                request == null ? null : request.providerReference()));
    }

    @PostMapping("/payments/{paymentId}/refund")
    @Operation(summary = "Rembourser un paiement réglé", description = "Émet un avoir sur sa facture. Si sa période "
            + "n'est pas terminée, elle est retirée de l'abonnement (dernière période uniquement) : fin immédiate des "
            + "droits, ou retour à l'échéance précédente pour un renouvellement non commencé.")
    @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    @ApiResponse(responseCode = "422", description = "Paiement non réglé ou non facturé, période qui n'est pas la dernière")
    PaymentResponse refund(@PathVariable UUID paymentId, @Valid @RequestBody(required = false) RefundRequest request) {
        return PaymentResponse.forAdministration(paymentAdminService.refund(paymentId,
                request == null ? null : request.refundReference(), request == null ? null : request.reason()));
    }

    @PostMapping("/payments/{paymentId}/cancel")
    @Operation(summary = "Annuler une commande en attente")
    PaymentResponse cancel(@PathVariable UUID paymentId) {
        return PaymentResponse.forAdministration(paymentAdminService.cancel(paymentId));
    }
}
