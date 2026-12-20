package com.kayconnect.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authentication.application.AccountEmail;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import com.kayconnect.support.CapturingAccountEmailSender;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class PasswordManagementIT extends ApiIntegrationTest {

    private static final String NEW_PASSWORD = "Nouveau-secret-tres-long-7";

    @Test
    void forgotPasswordSendsAResetLinkWithoutRevealingAccounts() throws Exception {
        UserSummary user = registerVerified();
        String unknown = uniqueEmail();

        String knownResponse = forgot(user.email()).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String unknownResponse = forgot(unknown).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        assertThat(knownResponse).isEqualTo(unknownResponse);
        assertThat(mailbox.lastSentTo(user.email(), AccountEmail.Type.PASSWORD_RESET).orElseThrow().actionUrl())
                .startsWith("https://app.kayconnect.test/reset-password?token=");
        assertThat(mailbox.sentTo(unknown)).isEmpty();
    }

    @Test
    void resetChangesThePasswordAndSignsOutEverywhere() throws Exception {
        UserSummary user = registerVerified();
        JsonNode session = login(user.email(), PASSWORD);
        forgot(user.email());

        reset(resetToken(user.email()), NEW_PASSWORD).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/users/me").with(bearer(session))).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", user.email(), "password", PASSWORD))))
                .andExpect(status().isUnauthorized());
        login(user.email(), NEW_PASSWORD);
        assertThat(mailbox.lastSentTo(user.email(), AccountEmail.Type.PASSWORD_CHANGED)).isPresent();
    }

    @Test
    void resetTokenIsSingleUseAndExpires() throws Exception {
        UserSummary user = registerVerified();
        forgot(user.email());
        String token = resetToken(user.email());
        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
        reset(token, "Encore-un-autre-secret-8").andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        UserSummary other = registerVerified();
        forgot(other.email());
        String expiring = resetToken(other.email());
        clock.advance(Duration.ofMinutes(61));
        reset(expiring, NEW_PASSWORD)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void weakNewPasswordDoesNotConsumeTheResetLink() throws Exception {
        UserSummary user = registerVerified();
        forgot(user.email());
        String token = resetToken(user.email());

        reset(token, "motdepasse123").andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void resetAlsoVerifiesAPendingAccount() throws Exception {
        String email = uniqueEmail();
        register(email);
        forgot(email);

        reset(resetToken(email), NEW_PASSWORD).andExpect(status().isNoContent());

        assertThat(userService.findByEmail(email).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void suspendedAccountDoesNotReceiveResetLinks() throws Exception {
        UserSummary user = registerVerified();
        userService.changeStatus(user.id(), UserStatus.SUSPENDED);

        forgot(user.email()).andExpect(status().isAccepted());

        assertThat(mailbox.lastSentTo(user.email(), AccountEmail.Type.PASSWORD_RESET)).isEmpty();
    }

    @Test
    void changePasswordKeepsCurrentSessionAndSignsOutOthers() throws Exception {
        UserSummary user = registerVerified();
        JsonNode current = login(user.email(), PASSWORD);
        JsonNode other = login(user.email(), PASSWORD);

        change(current, PASSWORD, NEW_PASSWORD).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/users/me").with(bearer(current))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users/me").with(bearer(other))).andExpect(status().isUnauthorized());
        login(user.email(), NEW_PASSWORD);
        assertThat(mailbox.lastSentTo(user.email(), AccountEmail.Type.PASSWORD_CHANGED)).isPresent();
    }

    @Test
    void changePasswordRequiresTheCurrentPasswordAndANewValue() throws Exception {
        JsonNode tokens = login(registerVerified().email(), PASSWORD);

        change(tokens, "Pas-le-bon-mot-de-passe", NEW_PASSWORD)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"));
        change(tokens, PASSWORD, PASSWORD)
                .andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"));
        change(tokens, PASSWORD, "court")
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/users/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD))))
                .andExpect(status().isUnauthorized());
    }

    private String resetToken(String email) {
        return CapturingAccountEmailSender.tokenOf(
                mailbox.lastSentTo(email, AccountEmail.Type.PASSWORD_RESET).orElseThrow());
    }

    private ResultActions forgot(String email) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email))));
    }

    private ResultActions reset(String token, String newPassword) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("token", token, "newPassword", newPassword))));
    }

    private ResultActions change(JsonNode tokens, String currentPassword, String newPassword) throws Exception {
        return mockMvc.perform(put("/api/v1/users/me/password").with(bearer(tokens))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("currentPassword", currentPassword, "newPassword", newPassword))));
    }
}
