package com.kayconnect.notifications.application;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des notifications ({@code kayconnect.notifications.*}).
 *
 * @param retryDelays      délais successifs avant chaque nouvelle tentative ; au-delà, la notification
 *                         est abandonnée (nombre de tentatives = délais + 1)
 * @param opsEmail         boîte d'exploitation KayConnect (notifications administratives), ou vide : aucune
 * @param contentRetention durée de conservation du contenu des notifications délivrées ou abandonnées
 */
@Validated
@ConfigurationProperties("kayconnect.notifications")
public record NotificationsProperties(@NotEmpty List<Duration> retryDelays, String opsEmail,
        @NotNull Duration contentRetention) {

    /**
     * Délai avant la tentative suivant la {@code attempt}-ième d'un cycle, ou {@code null} : plus de tentative.
     */
    public Duration retryDelayAfter(int attempt) {
        return attempt <= retryDelays.size() ? retryDelays.get(attempt - 1) : null;
    }

    public boolean hasOpsEmail() {
        return opsEmail != null && !opsEmail.isBlank();
    }
}
