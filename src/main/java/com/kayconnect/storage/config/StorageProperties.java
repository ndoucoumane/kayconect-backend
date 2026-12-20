package com.kayconnect.storage.config;

import com.kayconnect.common.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres du stockage objet ({@code kayconnect.storage.*}). Une variable d'environnement absente
 * empêche le démarrage avec un message explicite.
 */
@Validated
@ConfigurationProperties("kayconnect.storage")
public record StorageProperties(
        @NotBlank @Pattern(regexp = ValidationPatterns.HTTP_URL, message = "doit être une URL http(s) définie")
        String endpoint,
        @NotBlank @Pattern(regexp = ValidationPatterns.RESOLVED_VALUE, message = DEFINED) String region,
        @NotBlank @Pattern(regexp = ValidationPatterns.RESOLVED_VALUE, message = DEFINED) String bucket,
        @NotBlank @Pattern(regexp = ValidationPatterns.RESOLVED_VALUE, message = DEFINED) String accessKey,
        @NotBlank @Pattern(regexp = ValidationPatterns.RESOLVED_VALUE, message = DEFINED) String secretKey,
        boolean pathStyleAccess,
        boolean createBucketIfMissing,
        @NotNull Duration presignedUrlTtl) {

    static final String DEFINED = "doit être défini (variable d'environnement manquante ?)";
}
