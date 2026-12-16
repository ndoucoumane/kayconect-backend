package com.kayconect.cards;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CardLifecycleIT extends CardApiTestSupport {

    private UserSummary owner;
    private UUID profileId;

    @BeforeEach
    void createOwnerWithProfile() throws Exception {
        owner = createActiveUser();
        profileId = createProfile(owner);
    }

    @Test
    void publishSuspendReactivateArchive() throws Exception {
        JsonNode card = createCard(owner, profileId);

        action(owner, card, "publish")
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.publishedAt").exists());
        action(owner, card, "suspend")
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.suspendedAt").exists());
        action(owner, card, "reactivate")
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.suspendedAt").doesNotExist());
        action(owner, card, "archive")
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.archivedAt").exists())
                .andExpect(jsonPath("$.primary").value(false));
    }

    @Test
    void invalidTransitionsAreRejected() throws Exception {
        JsonNode card = createCard(owner, profileId);
        expectInvalidTransition(action(owner, card, "suspend"));
        expectInvalidTransition(action(owner, card, "reactivate"));

        published(owner, card);
        expectInvalidTransition(action(owner, card, "publish"));
        expectInvalidTransition(action(owner, card, "reactivate"));

        action(owner, card, "archive").andExpect(status().isOk());
        for (String action : new String[] {"publish", "suspend", "reactivate", "archive"}) {
            expectInvalidTransition(action(owner, card, action));
        }
        action(owner, card, "make-primary")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CARD_ARCHIVED"));
    }

    @Test
    void cardOfAnInactiveProfileCannotBePublishedOrReactivated() throws Exception {
        JsonNode draft = createCard(owner, profileId);
        JsonNode suspended = published(owner, createCard(owner, profileId));
        action(owner, suspended, "suspend").andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/profiles/{id}/deactivate", profileId).with(as(owner)))
                .andExpect(status().isOk());

        action(owner, draft, "publish")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFILE_INACTIVE"));
        action(owner, suspended, "reactivate")
                .andExpect(jsonPath("$.code").value("PROFILE_INACTIVE"));

        mockMvc.perform(post("/api/v1/profiles/{id}/activate", profileId).with(as(owner)));
        action(owner, draft, "publish").andExpect(status().isOk());
    }

    @Test
    void activeCardCannotBeMovedToAnInactiveProfile() throws Exception {
        JsonNode card = published(owner, createCard(owner, profileId));
        UUID inactiveProfile = createProfile(owner);
        mockMvc.perform(post("/api/v1/profiles/{id}/deactivate", inactiveProfile).with(as(owner)));

        mockMvc.perform(put("/api/v1/cards/{id}", card.get("id").asText()).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", inactiveProfile.toString(), "label", "X"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFILE_INACTIVE"));
    }

    private static void expectInvalidTransition(org.springframework.test.web.servlet.ResultActions result)
            throws Exception {
        result.andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_CARD_TRANSITION"));
    }
}
