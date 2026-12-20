package com.kayconnect.subscriptions.web;

import com.kayconnect.subscriptions.application.PaymentView;
import com.kayconnect.subscriptions.domain.BillingPeriod;
import com.kayconnect.subscriptions.domain.NegotiatedLimits;
import com.kayconnect.subscriptions.domain.Payment;
import com.kayconnect.subscriptions.domain.PaymentKind;
import com.kayconnect.subscriptions.domain.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        @Schema(description = "Référence à rappeler lors du règlement", example = "KC-7QH4M2XA") String reference,
        @Schema(description = "Organisation titulaire ; absent pour un abonnement personnel") UUID organizationId,
        String planCode,
        String planName,
        BillingPeriod billingPeriod,
        int seats,
        @Schema(description = "Contrat sur devis : limites négociées") NegotiatedLimitsResponse negotiatedLimits,
        PaymentKind kind,
        @Schema(description = "Prix de la période") long price,
        @Schema(description = "Déduction pour le temps restant sur l'abonnement remplacé") long credit,
        @Schema(description = "Montant à régler") long amount,
        String currency,
        PaymentStatus status,
        String provider,
        @Schema(description = "Consignes de règlement") String instructions,
        @Schema(description = "Date limite de règlement") Instant expiresAt,
        Instant paidAt,
        @Schema(description = "Référence de l'opération chez le prestataire (renseignée à la confirmation)")
        String providerReference,
        Instant periodStart,
        Instant periodEnd,
        @Schema(description = "Facture émise au paiement (GET /api/v1/invoices/{id})") UUID invoiceId,
        @Schema(description = "Remboursement : date") Instant refundedAt,
        @Schema(description = "Remboursement : avoir émis (GET /api/v1/invoices/{id})") UUID creditNoteId,
        Instant createdAt,
        @Schema(description = "Administration uniquement : utilisateur ayant commandé") UUID requestedBy) {

    @Schema(name = "NegotiatedLimits")
    public record NegotiatedLimitsResponse(Integer maxProfiles, Integer maxCards, Integer maxSeats) {

        static NegotiatedLimitsResponse from(NegotiatedLimits limits) {
            return limits == null ? null : new NegotiatedLimitsResponse(limits.maxProfiles(), limits.maxCards(), limits.maxSeats());
        }
    }

    static PaymentResponse from(PaymentView view) {
        return of(view, null);
    }

    static PaymentResponse forAdministration(PaymentView view) {
        return of(view, view.payment().getRequestedBy());
    }

    private static PaymentResponse of(PaymentView view, UUID requestedBy) {
        Payment payment = view.payment();
        return new PaymentResponse(payment.getId(), payment.getReference(), payment.getOrganizationId(),
                view.plan().getCode(), view.plan().getName(), payment.getBillingPeriod(), payment.getSeats(),
                NegotiatedLimitsResponse.from(payment.getNegotiatedLimits()), payment.getKind(), payment.getPrice(), payment.getCredit(), payment.getAmount(), payment.getCurrency(),
                view.status(), payment.getProvider(),
                view.status() == PaymentStatus.PENDING ? payment.getInstructions() : null,
                payment.getExpiresAt(), payment.getPaidAt(), payment.getProviderReference(), payment.getPeriodStart(),
                payment.getPeriodEnd(), payment.getInvoiceId(), payment.getRefundedAt(), payment.getCreditNoteId(),
                payment.getCreatedAt(), requestedBy);
    }
}
