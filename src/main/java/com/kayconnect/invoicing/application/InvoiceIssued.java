package com.kayconnect.invoicing.application;

import java.util.UUID;

/** Facture émise : son PDF est produit et stocké après validation de la transaction. */
public record InvoiceIssued(UUID invoiceId) {
}
