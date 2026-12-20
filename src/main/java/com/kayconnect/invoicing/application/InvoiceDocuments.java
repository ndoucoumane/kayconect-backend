package com.kayconnect.invoicing.application;

import com.kayconnect.invoicing.domain.Invoice;
import com.kayconnect.invoicing.infrastructure.InvoiceRepository;
import com.kayconnect.storage.ObjectStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * PDF des factures : produit et stocké après validation de l'émission (un échec de stockage
 * n'annule pas la facture), régénéré à l'identique s'il manque au téléchargement.
 */
@Component
class InvoiceDocuments {

    private static final Logger log = LoggerFactory.getLogger(InvoiceDocuments.class);

    private final InvoiceRepository invoiceRepository;
    private final InvoicePdfRenderer renderer;
    private final ObjectStorage storage;

    InvoiceDocuments(InvoiceRepository invoiceRepository, InvoicePdfRenderer renderer, ObjectStorage storage) {
        this.invoiceRepository = invoiceRepository;
        this.renderer = renderer;
        this.storage = storage;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    void store(InvoiceIssued event) {
        try {
            invoiceRepository.findById(event.invoiceId()).ifPresent(this::renderAndStore);
        } catch (RuntimeException ex) {
            log.error("Failed to store invoice PDF {}", event.invoiceId(), ex);
        }
    }

    /** À appeler dans une transaction (lignes de la facture chargées à la demande). */
    byte[] pdf(Invoice invoice) {
        try {
            return storage.get(key(invoice));
        } catch (RuntimeException ex) {
            log.warn("Invoice PDF {} missing from storage, rendering it again", invoice.getNumber());
            return renderAndStore(invoice);
        }
    }

    private byte[] renderAndStore(Invoice invoice) {
        String creditedNumber = invoice.isCreditNote()
                ? invoiceRepository.findById(invoice.getCreditedInvoiceId()).map(Invoice::getNumber).orElseThrow()
                : null;
        byte[] pdf = renderer.render(invoice, creditedNumber);
        storage.put(key(invoice), pdf, "application/pdf", "attachment; filename=\"" + invoice.getNumber() + ".pdf\"");
        return pdf;
    }

    private static String key(Invoice invoice) {
        return "invoices/" + invoice.getId() + ".pdf";
    }
}
