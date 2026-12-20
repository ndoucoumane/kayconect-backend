package com.kayconnect.invoicing.application;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres de facturation ({@code kayconnect.invoicing.*}) : mentions du vendeur et taxe.
 *
 * @param numberPrefix   préfixe des numéros : {@code {prefix}-{année}-{séquence sur 6 chiffres}}
 * @param creditNotePrefix préfixe des avoirs, numérotés dans leur propre séquence
 * @param taxRateBasisPoints taux de taxe inclus dans les prix, en points de base (1 800 = 18 %)
 */
@Validated
@ConfigurationProperties("kayconnect.invoicing")
public record InvoiceProperties(
        @NotBlank @Pattern(regexp = "[A-Z]{2,6}") String numberPrefix,
        @NotBlank @Pattern(regexp = "[A-Z]{2,6}") String creditNotePrefix,
        @NotBlank String sellerName,
        String sellerAddress,
        String sellerTaxId,
        String sellerRegistrationNumber,
        String sellerEmail,
        @NotBlank String taxLabel,
        @Min(0) @Max(10_000) int taxRateBasisPoints) {
}
