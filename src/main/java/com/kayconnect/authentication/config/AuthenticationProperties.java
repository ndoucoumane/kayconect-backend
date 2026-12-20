package com.kayconnect.authentication.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.kayconnect.common.validation.ValidationPatterns;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres d'authentification ({@code kayconnect.auth.*}). Validés au démarrage : un secret JWT
 * absent ou trop court empêche l'application de démarrer.
 */
@Validated
@ConfigurationProperties("kayconnect.auth")
public record AuthenticationProperties(
        @Valid @NotNull Jwt jwt,
        @NotNull Duration refreshTokenTtl,
        @NotNull Duration emailVerificationTtl,
        @NotNull Duration passwordResetTtl,
        @Min(1) int maxFailedLoginAttempts,
        @NotNull Duration loginLockDuration,
        @NotNull Duration emailResendCooldown) {

    /**
     * @param secret secret HMAC-SHA256, 32 caractères minimum (256 bits)
     */
    public record Jwt(
            @NotBlank @Size(min = 32)
            @Pattern(regexp = ValidationPatterns.RESOLVED_VALUE, message = "doit être défini (KAYCONNECT_JWT_SECRET)")
            String secret,
            @NotBlank String issuer,
            @NotNull Duration accessTokenTtl) {
    }
}
