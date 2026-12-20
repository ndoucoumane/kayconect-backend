package com.kayconnect.core.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres de sécurité HTTP ({@code kayconnect.http.*}) : origines CORS autorisées et limitation de débit.
 *
 * @param corsAllowedOrigins origines du frontend autorisées à appeler l'API depuis un navigateur
 */
@Validated
@ConfigurationProperties("kayconnect.http")
public record HttpSecurityProperties(@NotEmpty List<String> corsAllowedOrigins, @NotNull @Valid RateLimit rateLimit) {

    /**
     * Seaux à jetons en mémoire, par instance : authentification par IP, requêtes anonymes par IP,
     * requêtes authentifiées par utilisateur.
     */
    public record RateLimit(boolean enabled, @NotNull @Valid Limit authentication, @NotNull @Valid Limit anonymous,
            @NotNull @Valid Limit authenticated) {
    }

    /**
     * @param requests requêtes autorisées par période (rechargées progressivement)
     */
    public record Limit(@Positive long requests, @NotNull Duration period) {
    }
}
