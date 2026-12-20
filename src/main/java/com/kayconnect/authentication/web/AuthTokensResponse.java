package com.kayconnect.authentication.web;

import com.kayconnect.authentication.application.AuthTokens;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Duration;
import java.time.Instant;

public record AuthTokensResponse(
        @Schema(description = "JWT à envoyer dans l'en-tête Authorization: Bearer") String accessToken,
        @Schema(example = "Bearer") String tokenType,
        @Schema(description = "Durée de validité de l'access token, en secondes", example = "900") long expiresIn,
        @Schema(description = "Token opaque à usage unique, à échanger sur /auth/refresh") String refreshToken,
        Instant refreshTokenExpiresAt) {

    static AuthTokensResponse from(AuthTokens tokens, Instant now) {
        return new AuthTokensResponse(
                tokens.accessToken().value(),
                "Bearer",
                Math.max(0, Duration.between(now, tokens.accessToken().expiresAt()).toSeconds()),
                tokens.session().refreshToken(),
                tokens.session().refreshTokenExpiresAt());
    }
}
