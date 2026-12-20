package com.kayconnect.invoicing;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Avoir à émettre sur une facture (remboursement).
 *
 * @param sourceType       nature du remboursement (ex. {@code CARD_ORDER_REFUND}) ; avec {@code sourceId},
 *                         identifie l'avoir : un seul par remboursement
 * @param creditedInvoiceId facture créditée
 * @param lines            montants TTC rendus au client (positifs)
 */
public record CreditNoteDraft(String sourceType, UUID sourceId, UUID creditedInvoiceId, List<InvoiceDraft.Line> lines) {

    public CreditNoteDraft {
        Objects.requireNonNull(sourceType, "sourceType");
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(creditedInvoiceId, "creditedInvoiceId");
        if (lines == null || lines.isEmpty() || lines.stream().anyMatch(line -> line.unitAmount() <= 0)) {
            throw new IllegalArgumentException("A credit note has positive lines");
        }
        lines = List.copyOf(lines);
    }
}
