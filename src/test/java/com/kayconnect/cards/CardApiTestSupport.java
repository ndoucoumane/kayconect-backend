package com.kayconnect.cards;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Outillage des tests de cartes : profils et cartes créés via l'API.
 */
abstract class CardApiTestSupport extends ApiIntegrationTest {

    protected UUID createProfile(UserSummary owner) throws Exception {
        return UUID.fromString(readJson(mockMvc.perform(post("/api/v1/profiles").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Awa", "lastName", "Diop"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText());
    }

    protected ResultActions createCardRequest(UserSummary owner, UUID profileId, Map<String, ?> extra) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("profileId", profileId.toString(), "label", "Carte salon"));
        body.putAll(extra);
        return mockMvc.perform(post("/api/v1/cards").with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected JsonNode createCard(UserSummary owner, UUID profileId) throws Exception {
        return createCard(owner, profileId, Map.of());
    }

    protected JsonNode createCard(UserSummary owner, UUID profileId, Map<String, ?> extra) throws Exception {
        return readJson(createCardRequest(owner, profileId, extra)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    protected ResultActions action(UserSummary owner, JsonNode card, String action) throws Exception {
        return mockMvc.perform(post("/api/v1/cards/{id}/{action}", card.get("id").asText(), action).with(as(owner)));
    }

    protected JsonNode published(UserSummary owner, JsonNode card) throws Exception {
        return readJson(action(owner, card, "publish")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }
}
