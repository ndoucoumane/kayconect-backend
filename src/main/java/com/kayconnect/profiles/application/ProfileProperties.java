package com.kayconnect.profiles.application;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des profils ({@code kayconnect.profiles.*}).
 */
@Validated
@ConfigurationProperties("kayconnect.profiles")
public record ProfileProperties(
        @Min(1) int maxDocuments,
        @NotNull DataSize maxPhotoSize,
        @NotNull DataSize maxDocumentSize) {
}
