package com.kayconnect.cards;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * La carte d'un autre utilisateur est invisible : toute opération renvoie 404 et rien ne change.
 */
class CardIsolationIT extends CardApiTestSupport {

    @Test
    void anotherUsersCardCannotBeReadOrModified() throws Exception {
        UserSummary owner = createActiveUser();
        UUID profileId = createProfile(owner);
        JsonNode card = published(owner, createCard(owner, profileId));
        String id = card.get("id").asText();
        UserSummary intruder = createActiveUser();
        UUID intruderProfile = createProfile(intruder);

        List<MockHttpServletRequestBuilder> attempts = List.of(
                get("/api/v1/cards/{id}", id),
                put("/api/v1/cards/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", intruderProfile.toString(), "label", "Volée"))),
                put("/api/v1/cards/{id}/alias", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("alias", "volee-" + UUID.randomUUID().toString().substring(0, 6)))),
                delete("/api/v1/cards/{id}/alias", id),
                post("/api/v1/cards/{id}/suspend", id),
                post("/api/v1/cards/{id}/archive", id),
                post("/api/v1/cards/{id}/duplicate", id),
                post("/api/v1/cards/{id}/make-primary", id));
        for (MockHttpServletRequestBuilder attempt : attempts) {
            mockMvc.perform(attempt.with(as(intruder)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"));
        }

        mockMvc.perform(get("/api/v1/cards/{id}", id).with(as(owner)))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.profileId").value(profileId.toString()))
                .andExpect(jsonPath("$.primary").value(true));
        mockMvc.perform(get("/api/v1/cards").with(as(intruder))).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void cannotMoveMyCardToSomeoneElsesProfile() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = createCard(owner, createProfile(owner));
        UUID foreignProfile = createProfile(createActiveUser());

        mockMvc.perform(put("/api/v1/cards/{id}", card.get("id").asText()).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", foreignProfile.toString(), "label", "X"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
    }
}
