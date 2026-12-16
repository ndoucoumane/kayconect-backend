package com.kayconect.analytics.application;

import com.kayconect.common.validation.ValidationPatterns;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des analytics ({@code kayconect.analytics.*}).
 *
 * @param duplicateWindow           un même visiteur n'est recompté pour un même événement qu'après ce délai
 * @param rawRetention              durée de conservation des événements bruts (les agrégats restent)
 * @param countryHeader             en-tête de confiance (proxy/CDN) portant le pays du visiteur
 * @param maxClientEventsPerHour    événements déclarés par le navigateur, par visiteur et par heure
 */
@Validated
@ConfigurationProperties("kayconect.analytics")
public record AnalyticsProperties(
        @NotBlank @Size(min = 32)
        @Pattern(regexp = ValidationPatterns.RESOLVED_VALUE, message = "doit être défini (KAYCONECT_VISITOR_HASH_SECRET)")
        String visitorHashSecret,
        @NotNull Duration duplicateWindow,
        @NotNull Duration maxStatsPeriod,
        @NotNull Duration rawRetention,
        @NotBlank String countryHeader,
        @Min(1) int maxClientEventsPerHour) {
}
