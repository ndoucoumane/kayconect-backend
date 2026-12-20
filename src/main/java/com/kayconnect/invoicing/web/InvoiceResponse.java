package com.kayconnect.invoicing.web;

import com.kayconnect.invoicing.domain.Invoice;
import com.kayconnect.invoicing.domain.InvoiceKind;
import com.kayconnect.invoicing.domain.InvoiceParty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InvoiceResponse(
        UUID id,
        @Schema(example = "KC-2026-000123") String number,
        @Schema(description = "INVOICE, ou CREDIT_NOTE (avoir, numéro AV-…)") InvoiceKind kind,
        @Schema(description = "Avoir : facture créditée") UUID creditedInvoiceId,
        Instant issuedAt,
        @Schema(description = "Opération facturée (ex. SUBSCRIPTION_PAYMENT)") String sourceType,
        UUID sourceId,
        @Schema(description = "Organisation cliente ; absent pour un particulier") UUID organizationId,
        Party seller,
        Party customer,
        String currency,
        long netAmount,
        String taxLabel,
        @Schema(description = "Taux en points de base (1 800 = 18 %)") int taxRateBasisPoints,
        long taxAmount,
        long totalAmount,
        @Schema(description = "Détail uniquement") List<Line> lines) {

    @Schema(name = "InvoiceParty")
    public record Party(String name, String address, String taxId, String registrationNumber, String email) {

        static Party from(InvoiceParty party) {
            return new Party(party.name(), party.address(), party.taxId(), party.registrationNumber(), party.email());
        }
    }

    @Schema(name = "InvoiceLine")
    public record Line(String description, int quantity, long unitAmount, long amount) {
    }

    static InvoiceResponse summary(Invoice invoice) {
        return of(invoice, null);
    }

    static InvoiceResponse detail(Invoice invoice) {
        return of(invoice, invoice.getLines().stream()
                .map(line -> new Line(line.getDescription(), line.getQuantity(), line.getUnitAmount(), line.getAmount()))
                .toList());
    }

    private static InvoiceResponse of(Invoice invoice, List<Line> lines) {
        return new InvoiceResponse(invoice.getId(), invoice.getNumber(), invoice.getKind(),
                invoice.getCreditedInvoiceId(), invoice.getIssuedAt(), invoice.getSourceType(),
                invoice.getSourceId(), invoice.getOrganizationId(), Party.from(invoice.getSeller()),
                Party.from(invoice.getCustomer()), invoice.getCurrency(), invoice.getNetAmount(), invoice.getTaxLabel(),
                invoice.getTaxRateBasisPoints(), invoice.getTaxAmount(), invoice.getTotalAmount(), lines);
    }
}
