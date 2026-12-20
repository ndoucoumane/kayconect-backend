package com.kayconnect.core;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Limitation de débit : par IP pour l'authentification et les requêtes anonymes, par utilisateur sinon.
 */
@TestPropertySource(properties = {
        "kayconnect.http.rate-limit.enabled=true",
        "kayconnect.http.rate-limit.authentication.requests=3",
        "kayconnect.http.rate-limit.anonymous.requests=5",
        "kayconnect.http.rate-limit.authenticated.requests=4"
})
class RateLimitIT extends ApiIntegrationTest {

    @Test
    void authenticationAttemptsAreLimitedPerIp() throws Exception {
        for (int i = 0; i < 3; i++) {
            login("10.0.0.1").andExpect(status().isUnauthorized());
        }
        login("10.0.0.1").andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.status").value(429));
        login("10.0.0.2").andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousRequestsAreLimitedPerIpAndPaymentNotificationsAreNot() throws Exception {
        for (int i = 0; i < 5; i++) {
            anonymous("10.0.1.1").andExpect(status().isOk());
        }
        anonymous("10.0.1.1").andExpect(status().isTooManyRequests());
        anonymous("10.0.1.2").andExpect(status().isOk());
        for (int i = 0; i < 8; i++) {
            mockMvc.perform(post("/api/v1/public/payments/unknown/notifications").with(remoteAddr("10.0.1.1"))
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void authenticatedRequestsAreLimitedPerUser() throws Exception {
        UserSummary busy = createActiveUser();
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(get("/api/v1/users/me").with(as(busy)).with(remoteAddr("10.0.2.1")))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/v1/users/me").with(as(busy)).with(remoteAddr("10.0.2.9")))
                .andExpect(status().isTooManyRequests());
        mockMvc.perform(get("/api/v1/users/me").with(as(createActiveUser())).with(remoteAddr("10.0.2.1")))
                .andExpect(status().isOk());
    }

    private ResultActions login(String ip) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").with(remoteAddr(ip)).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", "nobody-" + ip + "@kayconnect.test", "password", "Mauvais-mot-de-passe-1"))));
    }

    private ResultActions anonymous(String ip) throws Exception {
        return mockMvc.perform(get("/api/v1/public/plans").with(remoteAddr(ip)));
    }

    private static RequestPostProcessor remoteAddr(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}
