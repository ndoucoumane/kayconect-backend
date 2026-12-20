package com.kayconnect.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class LoginIT extends ApiIntegrationTest {

    @Test
    void successfulLoginReturnsTokensThatGrantAccess() throws Exception {
        UserSummary user = registerVerified();

        JsonNode tokens = login(user.email().toUpperCase(), PASSWORD);

        assertThat(tokens.get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(tokens.get("expiresIn").asLong()).isBetween(890L, 900L);
        assertThat(tokens.get("accessToken").asText().split("\\.")).hasSize(3);
        assertThat(tokens.get("refreshToken").asText()).matches("^[0-9a-f-]{36}\\.[A-Za-z0-9_-]{43}$");
        mockMvc.perform(get("/api/v1/users/me").with(bearer(tokens)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.id().toString()))
                .andExpect(jsonPath("$.email").value(user.email()));
    }

    @Test
    void wrongPasswordAndUnknownEmailAreIndistinguishable() throws Exception {
        UserSummary user = registerVerified();

        String wrongPassword = loginRequest(user.email(), "Mauvais-mot-de-passe")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = loginRequest(uniqueEmail(), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @Test
    void repeatedFailuresTemporarilyLockTheAccount() throws Exception {
        UserSummary user = registerVerified();
        for (int attempt = 1; attempt <= 5; attempt++) {
            loginRequest(user.email(), "Mauvais-mot-de-passe").andExpect(status().isUnauthorized());
        }

        loginRequest(user.email(), PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));

        clock.advance(Duration.ofMinutes(16));
        login(user.email(), PASSWORD);
    }

    @Test
    void successfulLoginResetsTheFailureCounter() throws Exception {
        UserSummary user = registerVerified();
        for (int attempt = 1; attempt <= 4; attempt++) {
            loginRequest(user.email(), "Mauvais-mot-de-passe").andExpect(status().isUnauthorized());
        }
        login(user.email(), PASSWORD);
        for (int attempt = 1; attempt <= 4; attempt++) {
            loginRequest(user.email(), "Mauvais-mot-de-passe").andExpect(status().isUnauthorized());
        }

        login(user.email(), PASSWORD);
    }

    @Test
    void suspendedAndDeactivatedAccountsCannotSignIn() throws Exception {
        UserSummary suspended = registerVerified();
        UserSummary deactivated = registerVerified();
        userService.changeStatus(suspended.id(), UserStatus.SUSPENDED);
        userService.changeStatus(deactivated.id(), UserStatus.DEACTIVATED);

        loginRequest(suspended.email(), PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
        loginRequest(deactivated.email(), PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DEACTIVATED"));
        loginRequest(suspended.email(), "Mauvais-mot-de-passe")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userWithoutCredentialsCannotSignIn() throws Exception {
        UserSummary serviceCreated = createActiveUser();

        loginRequest(serviceCreated.email(), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    private ResultActions loginRequest(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password))));
    }
}
