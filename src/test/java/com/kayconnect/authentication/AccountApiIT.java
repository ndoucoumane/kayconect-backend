package com.kayconnect.authentication;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AccountApiIT extends ApiIntegrationTest {

    @Test
    void returnsTheCurrentUserProfile() throws Exception {
        UserSummary user = registerVerified();

        mockMvc.perform(get("/api/v1/users/me").with(bearer(login(user.email(), PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.id().toString()))
                .andExpect(jsonPath("$.email").value(user.email()))
                .andExpect(jsonPath("$.firstName").value("Awa"))
                .andExpect(jsonPath("$.locale").value("fr"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                // Son propre rôle seulement (affichage de l'administration) ; les routes /platform le revérifient.
                .andExpect(jsonPath("$.platformRole").value("NONE"));
    }

    @Test
    void updatesPersonalInformation() throws Exception {
        UserSummary user = registerVerified();
        JsonNode tokens = login(user.email(), PASSWORD);

        mockMvc.perform(put("/api/v1/users/me").with(bearer(tokens)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Aïssatou", "lastName", "Ndiaye",
                                "phone", "+221781234567", "locale", "en", "email", "pirate@kayconnect.test"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Aïssatou"))
                .andExpect(jsonPath("$.phone").value("+221781234567"))
                .andExpect(jsonPath("$.locale").value("en"))
                .andExpect(jsonPath("$.email").value(user.email()));
    }

    @Test
    void rejectsInvalidProfileData() throws Exception {
        JsonNode tokens = login(registerVerified().email(), PASSWORD);

        mockMvc.perform(put("/api/v1/users/me").with(bearer(tokens)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "", "lastName", "Ndiaye", "phone", "abc", "locale", "fr"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
