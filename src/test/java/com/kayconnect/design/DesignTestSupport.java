package com.kayconnect.design;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

abstract class DesignTestSupport extends ApiIntegrationTest {

    protected UserSummary superAdmin() {
        return userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);
    }

    protected JsonNode publishedCard(UserSummary owner) throws Exception {
        String profileId = readJson(mockMvc.perform(post("/api/v1/profiles").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("firstName", "Awa", "lastName", "Diop"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
        JsonNode card = readJson(mockMvc.perform(post("/api/v1/cards").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("profileId", profileId, "label", "Carte"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
        return card;
    }

    protected ResultActions applyDesign(UserSummary owner, JsonNode card, Map<String, ?> body) throws Exception {
        return mockMvc.perform(put("/api/v1/cards/{id}/design", card.get("id").asText()).with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    /** Crée et publie un modèle via l'API d'administration ; renvoie sa clé. */
    protected String publishedTemplate(UserSummary admin, String tier) throws Exception {
        String key = "test-" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> body = new HashMap<>(Map.of("key", key, "name", "Modèle " + key, "tier", tier,
                "displayOrder", 900, "design", DesignFixtures.lightJson()));
        mockMvc.perform(post("/api/v1/platform/design/templates").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/platform/design/templates/{key}/publish", key).with(as(admin)))
                .andExpect(status().isOk());
        return key;
    }
}
