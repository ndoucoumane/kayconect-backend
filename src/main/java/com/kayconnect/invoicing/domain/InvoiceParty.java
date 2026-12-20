package com.kayconnect.invoicing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Mentions d'une partie (vendeur ou client), figées à l'émission.
 *
 * @param address adresse sur une ou plusieurs lignes, ou {@code null}
 */
@Embeddable
public record InvoiceParty(
        @Column(name = "seller_name") String name,
        @Column(name = "seller_address") String address,
        @Column(name = "seller_tax_id") String taxId,
        @Column(name = "seller_registration_number") String registrationNumber,
        @Column(name = "seller_email") String email) {
}
