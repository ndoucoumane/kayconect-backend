package com.kayconect.cards.application;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des cartes ({@code kayconect.cards.*}).
 */
@Validated
@ConfigurationProperties("kayconect.cards")
public record CardProperties(@Min(1) int maxPerUser) {
}
