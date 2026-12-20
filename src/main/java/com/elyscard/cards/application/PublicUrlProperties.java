package com.elyscard.cards.application;

import com.elyscard.common.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Base des URLs publiques des cartes ({@code elyscard.public.base-url}), par exemple
 * {@code https://elyscard.com}.
 */
@Validated
@ConfigurationProperties("elyscard.public")
public record PublicUrlProperties(
        @NotBlank @Pattern(regexp = ValidationPatterns.HTTP_URL, message = "doit être une URL http(s) définie")
        String baseUrl) {
}
