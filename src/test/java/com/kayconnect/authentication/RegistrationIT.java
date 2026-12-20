package com.kayconnect.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.authentication.application.AccountEmail;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class RegistrationIT extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void registrationCreatesPendingAccountAndSendsVerificationEmail() throws Exception {
        String email = uniqueEmail();

        registerRequest(Map.of("email", "  " + email.toUpperCase() + " ", "password", PASSWORD,
                "firstName", "Awa", "lastName", "Diop", "phone", "+221771234567"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").exists());

        UserSummary user = userService.findByEmail(email).orElseThrow();
        assertThat(user.status()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(user.phone()).isEqualTo("+221771234567");
        AccountEmail verification = mailbox.lastSentTo(email, AccountEmail.Type.EMAIL_VERIFICATION).orElseThrow();
        assertThat(verification.firstName()).isEqualTo("Awa");
        assertThat(verification.actionUrl()).startsWith("https://app.kayconnect.test/verify-email?token=");
    }

    @Test
    void passwordIsStoredAsBcryptHashOnly() throws Exception {
        UserSummary user = register(uniqueEmail());

        String hash = jdbcTemplate.queryForObject(
                "select password_hash from user_credentials where user_id = ?", String.class, user.id());
        assertThat(hash).startsWith("{bcrypt}$2a$12$").doesNotContain(PASSWORD);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from one_time_tokens where user_id = ? and token_hash ~ '^[0-9a-f]{64}$'",
                Integer.class, user.id())).isEqualTo(1);
    }

    @Test
    void existingEmailGetsTheSameResponseAndNoNewAccount() throws Exception {
        String email = uniqueEmail();
        UserSummary original = register(email);

        String first = registerRequest(Map.of("email", uniqueEmail(), "password", PASSWORD, "firstName", "A", "lastName", "B"))
                .andReturn().getResponse().getContentAsString();
        String duplicate = registerRequest(Map.of("email", email.toUpperCase(), "password", "Autre-mot-de-passe-99",
                        "firstName", "Intrus", "lastName", "X"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        assertThat(duplicate).isEqualTo(first);
        assertThat(userService.findByEmail(email).orElseThrow()).isEqualTo(original);
        assertThat(mailbox.lastSentTo(email, AccountEmail.Type.ACCOUNT_ALREADY_EXISTS)).isPresent();
    }

    @Test
    void weakPasswordsAreRejected() throws Exception {
        String email = "awa.diop-" + System.nanoTime() + "@kayconnect.test";
        Map<String, String> cases = Map.of(
                "court-1", "VALIDATION_FAILED",
                "motdepasse123", "WEAK_PASSWORD",
                "aaaaaaaaaaaa", "WEAK_PASSWORD",
                email.substring(0, email.indexOf('@')) + "!!", "WEAK_PASSWORD");
        for (Map.Entry<String, String> entry : cases.entrySet()) {
            registerRequest(Map.of("email", email, "password", entry.getKey(), "firstName", "A", "lastName", "B"))
                    .andExpect(jsonPath("$.code").value(entry.getValue()));
        }
        assertThat(userService.findByEmail(email)).isEmpty();
    }

    @Test
    void invalidRegistrationDataIsRejected() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("email", "pas-un-email");
        body.put("password", PASSWORD);
        body.put("phone", "771234567");
        registerRequest(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(
                        org.hamcrest.Matchers.containsInAnyOrder("email", "firstName", "lastName", "phone")));
    }

    private ResultActions registerRequest(Map<String, ?> body) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }
}
