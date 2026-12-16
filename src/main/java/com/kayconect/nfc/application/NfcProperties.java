package com.kayconect.nfc.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres NFC ({@code kayconect.nfc.*}).
 *
 * @param sessionTtl durée de validité d'une session d'association (écriture puis confirmation)
 */
@Validated
@ConfigurationProperties("kayconect.nfc")
public record NfcProperties(@NotNull Duration sessionTtl) {
}
