package com.kayconnect.invoicing;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Facture à émettre pour une opération réglée.
 *
 * @param sourceType nature de l'opération (ex. {@code SUBSCRIPTION_PAYMENT}) ; avec {@code sourceId},
 *                   identifie la facture : une seule par opération
 * @param userId     client particulier, ou {@code null}
 * @param organizationId client organisation, ou {@code null}
 * @param lines      montants TTC ; une ligne négative porte une déduction (crédit)
 */
public record InvoiceDraft(String sourceType, UUID sourceId, UUID userId, UUID organizationId, String currency,
        List<Line> lines) {

    public InvoiceDraft {
        Objects.requireNonNull(sourceType, "sourceType");
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(currency, "currency");
        if ((userId == null) == (organizationId == null)) {
            throw new IllegalArgumentException("Exactly one of userId and organizationId is required");
        }
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("An invoice has at least one line");
        }
        lines = List.copyOf(lines);
    }

    /**
     * @param unitAmount prix unitaire TTC, en unités de la devise
     */
    public record Line(String description, int quantity, long unitAmount) {

        public Line {
            Objects.requireNonNull(description, "description");
            if (quantity < 1) {
                throw new IllegalArgumentException("quantity must be positive");
            }
        }

        public long amount() {
            return Math.multiplyExact(unitAmount, quantity);
        }
    }
}
