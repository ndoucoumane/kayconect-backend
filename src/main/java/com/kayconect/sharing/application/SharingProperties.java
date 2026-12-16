package com.kayconect.sharing.application;

import com.kayconect.common.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres du partage ({@code kayconect.sharing.*}).
 *
 * @param duplicateScanWindow un même visiteur qui accède à nouveau à la carte dans cet intervalle
 *                            n'est pas recompté
 */
@Validated
@ConfigurationProperties("kayconect.sharing")
public record SharingProperties(
        @NotBlank @Size(min = 32)
        @Pattern(regexp = ValidationPatterns.RESOLVED_VALUE, message = "doit être défini (KAYCONECT_VISITOR_HASH_SECRET)")
        String visitorHashSecret,
        @NotNull Duration duplicateScanWindow,
        @NotNull Duration maxStatsPeriod) {
}
