package com.kayconnect.invoicing.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.invoicing.domain.Invoice;
import com.kayconnect.invoicing.infrastructure.InvoiceRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultation des factures : celles de l'utilisateur courant ({@code organizationId} nul), celles
 * d'une organisation ({@link Permission#BILLING_MANAGE}), ou toutes (SUPER_ADMIN). Une facture
 * inaccessible est introuvable.
 */
@Service
@Transactional(readOnly = true)
public class InvoiceQueryService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "issuedAt", "number");

    private final InvoiceRepository invoiceRepository;
    private final InvoiceDocuments documents;
    private final AuthorizationService authorizationService;

    InvoiceQueryService(InvoiceRepository invoiceRepository, InvoiceDocuments documents,
            AuthorizationService authorizationService) {
        this.invoiceRepository = invoiceRepository;
        this.documents = documents;
        this.authorizationService = authorizationService;
    }

    public record InvoicePdf(String number, byte[] content) {
    }

    public Page<Invoice> list(UUID organizationId, Pageable pageable) {
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
        if (organizationId == null) {
            return invoiceRepository.findByUserId(authorizationService.personalContext().userId(), sorted);
        }
        authorizationService.requirePermission(organizationId, Permission.BILLING_MANAGE);
        return invoiceRepository.findByOrganizationId(organizationId, sorted);
    }

    /** Avec ses lignes, chargées ici : la réponse est construite hors transaction. */
    public Invoice get(UUID invoiceId) {
        Invoice invoice = requireReadable(invoiceId);
        invoice.getLines();
        return invoice;
    }

    public InvoicePdf pdf(UUID invoiceId) {
        Invoice invoice = requireReadable(invoiceId);
        return new InvoicePdf(invoice.getNumber(), documents.pdf(invoice));
    }

    public Page<Invoice> search(String number, Pageable pageable) {
        authorizationService.platformContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
        return invoiceRepository.search(number == null ? null : number.strip().toUpperCase(Locale.ROOT), sorted);
    }

    private Invoice requireReadable(UUID invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId).orElseThrow(InvoiceQueryService::notFound);
        if (invoice.getUserId() != null) {
            if (!invoice.getUserId().equals(authorizationService.personalContext().userId())) {
                throw notFound();
            }
        } else {
            authorizationService.requirePermission(invoice.getOrganizationId(), Permission.BILLING_MANAGE);
        }
        return invoice;
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("INVOICE_NOT_FOUND", "Facture introuvable.");
    }
}
