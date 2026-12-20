package com.kayconnect.nfc.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres NFC ({@code kayconnect.nfc.*}).
 *
 * @param sessionTtl durée de validité d'une session d'association (écriture puis confirmation)
 */
@Validated
@ConfigurationProperties("kayconnect.nfc")
public record NfcProperties(@NotNull Duration sessionTtl) {
}
