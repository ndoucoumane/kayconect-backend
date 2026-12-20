package com.kayconnect.invoicing;

import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.invoicing.application.InvoiceIssued;
import com.kayconnect.invoicing.application.InvoiceProperties;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.invoicing.domain.Invoice;
import com.kayconnect.invoicing.domain.InvoiceKind;
import com.kayconnect.invoicing.domain.InvoiceLine;
import com.kayconnect.invoicing.domain.InvoiceParty;
import com.kayconnect.invoicing.infrastructure.InvoiceRepository;
import com.kayconnect.organizations.OrganizationBillingDetails;
import com.kayconnect.organizations.OrganizationDirectory;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Invoicing : émission des factures par les modules qui vendent.
 */
@Service
@Transactional(readOnly = true)
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final UserService userService;
    private final OrganizationDirectory organizationDirectory;
    private final ApplicationEventPublisher eventPublisher;
    private final InvoiceProperties properties;
    private final Clock clock;

    InvoiceService(InvoiceRepository invoiceRepository, UserService userService,
            OrganizationDirectory organizationDirectory, ApplicationEventPublisher eventPublisher,
            InvoiceProperties properties, Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.userService = userService;
        this.organizationDirectory = organizationDirectory;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Émet la facture de l'opération, dans la transaction de l'appelant. Idempotent : une opération
     * déjà facturée renvoie sa facture existante.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedInvoice issue(InvoiceDraft draft) {
        Optional<Invoice> existing = invoiceRepository.findBySourceTypeAndSourceId(draft.sourceType(), draft.sourceId());
        if (existing.isPresent()) {
            return new IssuedInvoice(existing.get().getId(), existing.get().getNumber());
        }
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        int year = issuedAt.atZone(ZoneOffset.UTC).getYear();
        String number = "%s-%d-%06d".formatted(properties.numberPrefix(), year,
                invoiceRepository.nextNumber(InvoiceKind.INVOICE.name(), year));
        Invoice invoice = invoiceRepository.saveAndFlush(new Invoice(number, issuedAt, draft.sourceType(),
                draft.sourceId(), draft.userId(), draft.organizationId(), seller(), customer(draft), draft.currency(),
                properties.taxLabel(), properties.taxRateBasisPoints(),
                draft.lines().stream()
                        .map(line -> new InvoiceLine(line.description(), line.quantity(), line.unitAmount()))
                        .toList()));
        eventPublisher.publishEvent(new InvoiceIssued(invoice.getId()));
        return new IssuedInvoice(invoice.getId(), invoice.getNumber());
    }

    /**
     * Émet un avoir sur une facture, dans la transaction de l'appelant. Idempotent par remboursement ;
     * le total des avoirs d'une facture ne dépasse jamais son montant.
     *
     * @throws BusinessRuleException montant supérieur au reste à créditer
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedInvoice issueCreditNote(CreditNoteDraft draft) {
        Optional<Invoice> existing = invoiceRepository.findBySourceTypeAndSourceId(draft.sourceType(), draft.sourceId());
        if (existing.isPresent()) {
            return new IssuedInvoice(existing.get().getId(), existing.get().getNumber());
        }
        Invoice credited = invoiceRepository.findLockedById(draft.creditedInvoiceId())
                .filter(invoice -> !invoice.isCreditNote())
                .orElseThrow(() -> new IllegalArgumentException("Unknown invoice " + draft.creditedInvoiceId()));
        long amount = draft.lines().stream().mapToLong(InvoiceDraft.Line::amount).reduce(0, Math::addExact);
        if (invoiceRepository.sumCredited(credited.getId()) + amount > credited.getTotalAmount()) {
            throw new BusinessRuleException("CREDIT_EXCEEDS_INVOICE",
                    "Le remboursement dépasse le montant restant de la facture " + credited.getNumber() + ".");
        }
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        int year = issuedAt.atZone(ZoneOffset.UTC).getYear();
        String number = "%s-%d-%06d".formatted(properties.creditNotePrefix(), year,
                invoiceRepository.nextNumber(InvoiceKind.CREDIT_NOTE.name(), year));
        Invoice note = invoiceRepository.saveAndFlush(Invoice.creditNote(number, issuedAt, draft.sourceType(),
                draft.sourceId(), credited, draft.lines().stream()
                        .map(line -> new InvoiceLine(line.description(), line.quantity(), line.unitAmount()))
                        .toList()));
        eventPublisher.publishEvent(new InvoiceIssued(note.getId()));
        return new IssuedInvoice(note.getId(), note.getNumber());
    }

    public Optional<IssuedInvoice> findBySource(String sourceType, UUID sourceId) {
        return invoiceRepository.findBySourceTypeAndSourceId(sourceType, sourceId)
                .map(invoice -> new IssuedInvoice(invoice.getId(), invoice.getNumber()));
    }

    private InvoiceParty seller() {
        return new InvoiceParty(properties.sellerName(), blankToNull(properties.sellerAddress()),
                blankToNull(properties.sellerTaxId()), blankToNull(properties.sellerRegistrationNumber()),
                blankToNull(properties.sellerEmail()));
    }

    private InvoiceParty customer(InvoiceDraft draft) {
        if (draft.userId() != null) {
            UserSummary user = userService.getUser(draft.userId());
            return new InvoiceParty(user.firstName() + " " + user.lastName(), null, null, null, user.email());
        }
        OrganizationBillingDetails organization = organizationDirectory.findBillingDetails(draft.organizationId())
                .orElseThrow(() -> new IllegalStateException("Unknown organization " + draft.organizationId()));
        String address = Stream.of(organization.addressLine(), organization.city(), organization.countryCode())
                .filter(Objects::nonNull)
                .filter(part -> !part.isBlank())
                .collect(Collectors.joining(", "));
        return new InvoiceParty(organization.legalName(), blankToNull(address), organization.taxId(),
                organization.registrationNumber(), organization.email());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
