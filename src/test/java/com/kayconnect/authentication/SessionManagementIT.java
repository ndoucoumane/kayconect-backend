package com.kayconnect.authentication;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class SessionManagementIT extends ApiIntegrationTest {

    @Test
    void listsConnectedDevicesAndRevokesOne() throws Exception {
        UserSummary user = registerVerified();
        JsonNode laptop = loginWithDevice(user.email(), "Mozilla/5.0 (Windows NT 10.0)");
        JsonNode phone = loginWithDevice(user.email(), "KayConnect/1.0 (Android 14)");
        String phoneSessionId = phone.get("refreshToken").asText().split("\\.")[0];

        mockMvc.perform(get("/api/v1/users/me/sessions").with(bearer(laptop)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.current == true)].userAgent").value("Mozilla/5.0 (Windows NT 10.0)"))
                .andExpect(jsonPath("$[?(@.current == false)].id").value(phoneSessionId))
                .andExpect(jsonPath("$[0].ipAddress").exists());

        mockMvc.perform(delete("/api/v1/users/me/sessions/{id}", phoneSessionId).with(bearer(laptop)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/users/me").with(bearer(phone))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me/sessions").with(bearer(laptop)))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void cannotRevokeAnotherUsersSession() throws Exception {
        JsonNode alice = login(registerVerified().email(), PASSWORD);
        JsonNode bob = login(registerVerified().email(), PASSWORD);
        String bobSessionId = bob.get("refreshToken").asText().split("\\.")[0];

        mockMvc.perform(delete("/api/v1/users/me/sessions/{id}", bobSessionId).with(bearer(alice)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/users/me").with(bearer(bob))).andExpect(status().isOk());
    }

    @Test
    void suspendingAnAccountCutsAllSessionsImmediately() throws Exception {
        UserSummary user = registerVerified();
        JsonNode first = login(user.email(), PASSWORD);
        JsonNode second = login(user.email(), PASSWORD);

        userService.changeStatus(user.id(), UserStatus.SUSPENDED);

        mockMvc.perform(get("/api/v1/users/me").with(bearer(first))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me").with(bearer(second))).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", first.get("refreshToken").asText()))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deactivatingAnAccountCutsAllSessions() throws Exception {
        UserSummary user = registerVerified();
        JsonNode tokens = login(user.email(), PASSWORD);

        userService.changeStatus(user.id(), UserStatus.DEACTIVATED);

        mockMvc.perform(get("/api/v1/users/me").with(bearer(tokens))).andExpect(status().isUnauthorized());
    }

    private JsonNode loginWithDevice(String email, String userAgent) throws Exception {
        return readJson(mockMvc.perform(post("/api/v1/auth/login")
                        .header(HttpHeaders.USER_AGENT, userAgent)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }
}
