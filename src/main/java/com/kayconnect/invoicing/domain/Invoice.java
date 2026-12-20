package com.kayconnect.invoicing.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Facture émise : aucune méthode de modification, et la base refuse toute mise à jour ou
 * suppression. Les montants sont TTC ; le hors-taxe et la taxe en sont déduits au taux en vigueur
 * à l'émission.
 */
@Entity
@Table(name = "invoices")
public class Invoice extends AuditableEntity {

    @Column(name = "number", nullable = false, updatable = false)
    private String number;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false)
    private InvoiceKind kind;

    @Column(name = "credited_invoice_id", updatable = false)
    private UUID creditedInvoiceId;

    @Column(name = "source_type", nullable = false, updatable = false)
    private String sourceType;

    @Column(name = "source_id", nullable = false, updatable = false)
    private UUID sourceId;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Embedded
    private InvoiceParty seller;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "name", column = @Column(name = "customer_name")),
            @AttributeOverride(name = "address", column = @Column(name = "customer_address")),
            @AttributeOverride(name = "taxId", column = @Column(name = "customer_tax_id")),
            @AttributeOverride(name = "registrationNumber",
                    column = @Column(name = "customer_registration_number")),
            @AttributeOverride(name = "email", column = @Column(name = "customer_email"))})
    private InvoiceParty customer;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Column(name = "tax_label", nullable = false, updatable = false)
    private String taxLabel;

    /** Taux en points de base (1 800 = 18 %). */
    @Column(name = "tax_rate_bp", nullable = false, updatable = false)
    private int taxRateBasisPoints;

    @Column(name = "net_amount", nullable = false, updatable = false)
    private long netAmount;

    @Column(name = "tax_amount", nullable = false, updatable = false)
    private long taxAmount;

    @Column(name = "total_amount", nullable = false, updatable = false)
    private long totalAmount;

    @ElementCollection
    @CollectionTable(name = "invoice_lines", joinColumns = @JoinColumn(name = "invoice_id"))
    @OrderColumn(name = "position")
    private List<InvoiceLine> lines = new ArrayList<>();

    protected Invoice() {
    }

    public Invoice(String number, Instant issuedAt, String sourceType, UUID sourceId, UUID userId, UUID organizationId,
            InvoiceParty seller, InvoiceParty customer, String currency, String taxLabel, int taxRateBasisPoints,
            List<InvoiceLine> lines) {
        this.kind = InvoiceKind.INVOICE;
        this.number = Objects.requireNonNull(number, "number");
        this.issuedAt = Objects.requireNonNull(issuedAt, "issuedAt");
        this.sourceType = Objects.requireNonNull(sourceType, "sourceType");
        this.sourceId = Objects.requireNonNull(sourceId, "sourceId");
        this.userId = userId;
        this.organizationId = organizationId;
        this.seller = Objects.requireNonNull(seller, "seller");
        this.customer = Objects.requireNonNull(customer, "customer");
        this.currency = Objects.requireNonNull(currency, "currency");
        this.taxLabel = Objects.requireNonNull(taxLabel, "taxLabel");
        this.taxRateBasisPoints = taxRateBasisPoints;
        this.lines = new ArrayList<>(lines);
        this.totalAmount = lines.stream().mapToLong(InvoiceLine::getAmount).sum();
        if (totalAmount < 0) {
            throw new IllegalArgumentException("Invoice total cannot be negative");
        }
        this.netAmount = BigDecimal.valueOf(totalAmount).multiply(BigDecimal.valueOf(10_000))
                .divide(BigDecimal.valueOf(10_000L + taxRateBasisPoints), 0, RoundingMode.HALF_UP)
                .longValueExact();
        this.taxAmount = totalAmount - netAmount;
    }

    /**
     * Avoir sur {@code credited} : mêmes vendeur, client, devise et taxe que la facture créditée ; les
     * montants (positifs) sont ceux rendus au client.
     */
    public static Invoice creditNote(String number, Instant issuedAt, String sourceType, UUID sourceId,
            Invoice credited, List<InvoiceLine> lines) {
        Invoice note = new Invoice(number, issuedAt, sourceType, sourceId, credited.userId, credited.organizationId,
                credited.seller, credited.customer, credited.currency, credited.taxLabel, credited.taxRateBasisPoints,
                lines);
        note.kind = InvoiceKind.CREDIT_NOTE;
        note.creditedInvoiceId = credited.getId();
        return note;
    }

    public boolean isCreditNote() {
        return kind == InvoiceKind.CREDIT_NOTE;
    }

    public InvoiceKind getKind() {
        return kind;
    }

    public UUID getCreditedInvoiceId() {
        return creditedInvoiceId;
    }

    public String getNumber() {
        return number;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public String getSourceType() {
        return sourceType;
    }

    public UUID getSourceId() {
        return sourceId;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public InvoiceParty getSeller() {
        return seller;
    }

    public InvoiceParty getCustomer() {
        return customer;
    }

    public String getCurrency() {
        return currency;
    }

    public String getTaxLabel() {
        return taxLabel;
    }

    public int getTaxRateBasisPoints() {
        return taxRateBasisPoints;
    }

    public long getNetAmount() {
        return netAmount;
    }

    public long getTaxAmount() {
        return taxAmount;
    }

    public long getTotalAmount() {
        return totalAmount;
    }

    public List<InvoiceLine> getLines() {
        return List.copyOf(lines);
    }
}
