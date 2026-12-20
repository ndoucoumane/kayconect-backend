package com.kayconnect.invoicing.domain;

/**
 * Nature du document : facture, ou avoir qui en annule tout ou partie (remboursement).
 */
public enum InvoiceKind {
    INVOICE,
    CREDIT_NOTE
}
