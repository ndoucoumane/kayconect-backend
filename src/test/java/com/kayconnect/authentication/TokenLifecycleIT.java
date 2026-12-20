package com.kayconnect.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.ResultActions;

class TokenLifecycleIT extends ApiIntegrationTest {

    private static final String TEST_SECRET = "test-only-jwt-secret-not-for-production-0123456789";

    @Test
    void missingOrMalformedAccessTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        mockMvc.perform(get("/api/v1/users/me").with(bearer("not-a-jwt")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"));
    }

    @Test
    void tamperedOrForeignTokensAreRejected() throws Exception {
        UserSummary user = registerVerified();
        JsonNode tokens = login(user.email(), PASSWORD);
        String accessToken = tokens.get("accessToken").asText();
        String sessionId = tokens.get("refreshToken").asText().split("\\.")[0];
        UserSummary victim = registerVerified();

        String[] parts = accessToken.split("\\.");
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(java.util.Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                        .replace(user.id().toString(), victim.id().toString()).getBytes(StandardCharsets.UTF_8));
        expectInvalid(parts[0] + "." + forgedPayload + "." + parts[2]);

        expectInvalid(sign("another-secret-of-at-least-thirty-two-characters!!", user.id(), sessionId, "kayconnect",
                Instant.now().plusSeconds(600)));
        expectInvalid(sign(TEST_SECRET, user.id(), sessionId, "someone-else", Instant.now().plusSeconds(600)));
        expectInvalid(sign(TEST_SECRET, user.id(), null, "kayconnect", Instant.now().plusSeconds(600)));
        expectInvalid(sign(TEST_SECRET, victim.id(), sessionId, "kayconnect", Instant.now().plusSeconds(600)));
    }

    @Test
    void accessTokenExpiresAfterFifteenMinutes() throws Exception {
        JsonNode tokens = login(registerVerified().email(), PASSWORD);
        clock.advance(Duration.ofMinutes(14));
        mockMvc.perform(get("/api/v1/users/me").with(bearer(tokens))).andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(2));
        expectInvalid(tokens.get("accessToken").asText());
    }

    @Test
    void refreshRotatesTokens() throws Exception {
        JsonNode tokens = login(registerVerified().email(), PASSWORD);

        JsonNode renewed = readJson(refresh(tokens.get("refreshToken").asText())
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        assertThat(renewed.get("refreshToken").asText()).isNotEqualTo(tokens.get("refreshToken").asText());
        assertThat(renewed.get("refreshToken").asText().split("\\.")[0])
                .isEqualTo(tokens.get("refreshToken").asText().split("\\.")[0]);
        mockMvc.perform(get("/api/v1/users/me").with(bearer(renewed))).andExpect(status().isOk());
        refresh(renewed.get("refreshToken").asText()).andExpect(status().isOk());
    }

    @Test
    void reusingARotatedRefreshTokenRevokesTheSession() throws Exception {
        JsonNode tokens = login(registerVerified().email(), PASSWORD);
        JsonNode renewed = readJson(refresh(tokens.get("refreshToken").asText())
                .andReturn().getResponse().getContentAsString());

        refresh(tokens.get("refreshToken").asText())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        refresh(renewed.get("refreshToken").asText()).andExpect(status().isUnauthorized());
        expectInvalid(renewed.get("accessToken").asText());
    }

    @Test
    void invalidOrExpiredRefreshTokensAreRejected() throws Exception {
        JsonNode tokens = login(registerVerified().email(), PASSWORD);
        String refreshToken = tokens.get("refreshToken").asText();

        refresh("garbage").andExpect(status().isUnauthorized());
        refresh(UUID.randomUUID() + ".secret").andExpect(status().isUnauthorized());
        refresh(refreshToken.split("\\.")[0] + ".wrong-secret").andExpect(status().isUnauthorized());
        refresh(refreshToken).andExpect(status().isOk());

        JsonNode other = login(registerVerified().email(), PASSWORD);
        clock.advance(Duration.ofDays(31));
        refresh(other.get("refreshToken").asText()).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheSessionImmediately() throws Exception {
        JsonNode tokens = login(registerVerified().email(), PASSWORD);

        logout(tokens.get("refreshToken").asText()).andExpect(status().isNoContent());

        expectInvalid(tokens.get("accessToken").asText());
        refresh(tokens.get("refreshToken").asText()).andExpect(status().isUnauthorized());
        logout(tokens.get("refreshToken").asText()).andExpect(status().isNoContent());
        logout("garbage").andExpect(status().isNoContent());
    }

    private void expectInvalid(String accessToken) throws Exception {
        mockMvc.perform(get("/api/v1/users/me").with(bearer(accessToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("refreshToken", refreshToken))));
    }

    private ResultActions logout(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("refreshToken", refreshToken))));
    }

    private static String sign(String secret, UUID userId, String sessionId, String issuer, Instant expiresAt) {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(userId.toString())
                .issuedAt(Instant.now())
                .expiresAt(expiresAt);
        if (sessionId != null) {
            claims.claim("sid", sessionId);
        }
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }
}
