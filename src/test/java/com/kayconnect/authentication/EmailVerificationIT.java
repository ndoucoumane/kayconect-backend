package com.kayconnect.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authentication.application.AccountEmail;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.support.ApiIntegrationTest;
import com.kayconnect.support.CapturingAccountEmailSender;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class EmailVerificationIT extends ApiIntegrationTest {

    @Test
    void verificationActivatesTheAccount() throws Exception {
        String email = uniqueEmail();
        register(email);

        verify(verificationToken(email)).andExpect(status().isNoContent());

        assertThat(userService.findByEmail(email).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        mockMvc.perform(get("/api/v1/users/me").with(bearer(login(email, PASSWORD))))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void verificationTokenIsSingleUse() throws Exception {
        String email = uniqueEmail();
        register(email);
        String token = verificationToken(email);

        verify(token).andExpect(status().isNoContent());
        verify(token)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void expiredOrUnknownTokenIsRejected() throws Exception {
        String email = uniqueEmail();
        register(email);
        String token = verificationToken(email);
        clock.advance(Duration.ofHours(25));

        verify(token).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        verify("inconnu").andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        assertThat(userService.findByEmail(email).orElseThrow().status()).isEqualTo(UserStatus.PENDING_VERIFICATION);
    }

    @Test
    void resendReplacesThePreviousLinkAndIsThrottled() throws Exception {
        String email = uniqueEmail();
        register(email);
        String first = verificationToken(email);

        clock.advance(Duration.ofSeconds(61));
        resend(email).andExpect(status().isAccepted());
        String second = verificationToken(email);
        int sentBeforeThrottle = mailbox.sentTo(email).size();
        resend(email).andExpect(status().isAccepted());

        assertThat(second).isNotEqualTo(first);
        assertThat(mailbox.sentTo(email)).hasSize(sentBeforeThrottle);
        verify(first).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        verify(second).andExpect(status().isNoContent());
    }

    @Test
    void resendIsSilentForUnknownOrVerifiedAddresses() throws Exception {
        String unknown = uniqueEmail();
        String verified = registerVerified().email();
        int sentToVerified = mailbox.sentTo(verified).size();
        clock.advance(Duration.ofMinutes(2));

        String unknownResponse = resend(unknown).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String verifiedResponse = resend(verified).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownResponse).isEqualTo(verifiedResponse);
        assertThat(mailbox.sentTo(unknown)).isEmpty();
        assertThat(mailbox.sentTo(verified)).hasSize(sentToVerified);
    }

    @Test
    void unverifiedUserCanSignInWithRestrictedAccess() throws Exception {
        String email = uniqueEmail();
        register(email);
        JsonNode tokens = login(email, PASSWORD);

        mockMvc.perform(get("/api/v1/users/me").with(bearer(tokens)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"));
        mockMvc.perform(post("/api/v1/organizations").with(bearer(tokens))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Pas encore"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVE"));

        verify(verificationToken(email)).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/organizations").with(bearer(tokens))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", uniqueName("Vérifiée")))))
                .andExpect(status().isCreated());
    }

    private String verificationToken(String email) {
        return CapturingAccountEmailSender.tokenOf(
                mailbox.lastSentTo(email, AccountEmail.Type.EMAIL_VERIFICATION).orElseThrow());
    }

    private ResultActions verify(String token) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/verify-email")
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("token", token))));
    }

    private ResultActions resend(String email) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/resend-verification")
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("email", email))));
    }
}
