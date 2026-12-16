package com.kayconect.cards.application;

import com.kayconect.common.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Base des URLs publiques des cartes ({@code kayconect.public.base-url}), par exemple
 * {@code https://kayconect.com}.
 */
@Validated
@ConfigurationProperties("kayconect.public")
public record PublicUrlProperties(
        @NotBlank @Pattern(regexp = ValidationPatterns.HTTP_URL, message = "doit être une URL http(s) définie")
        String baseUrl) {
}
