package com.kayconect.cards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

/**
 * Accès public sans authentification : seule une carte ACTIVE dont le profil est actif est exposée,
 * et toutes les indisponibilités produisent la même réponse.
 */
class PublicCardAccessIT extends CardApiTestSupport {

    private UserSummary owner;
    private UUID profileId;
    private String unavailableBody;

    @BeforeEach
    void createOwnerWithProfile() throws Exception {
        owner = createActiveUser();
        profileId = createProfile(owner);
        unavailableBody = mockMvc.perform(get("/api/v1/public/cards/{id}", "ZZZZZZZZZZZZ"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void activeCardIsPubliclyResolvableByPublicIdAndAlias() throws Exception {
        String alias = "pub-" + UUID.randomUUID().toString().substring(0, 8);
        JsonNode card = published(owner, createCard(owner, profileId, Map.of("alias", alias)));
        String publicId = card.get("publicId").asText();

        mockMvc.perform(get("/api/v1/public/cards/{id}", publicId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicId").value(publicId))
                .andExpect(jsonPath("$.permanentUrl").value("https://kayconect.test/p/" + publicId))
                .andExpect(jsonPath("$.alias").value(alias))
                .andExpect(jsonPath("$.label").doesNotExist())
                .andExpect(jsonPath("$.id").doesNotExist());
        mockMvc.perform(get("/api/v1/public/cards/alias/{alias}", alias))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicId").value(publicId));
    }

    @Test
    void draftSuspendedAndArchivedCardsAreNotExposed() throws Exception {
        JsonNode draft = createCard(owner, profileId);
        expectUnavailable(draft.get("publicId").asText());

        JsonNode card = published(owner, createCard(owner, profileId));
        String publicId = card.get("publicId").asText();
        action(owner, card, "suspend").andExpect(status().isOk());
        expectUnavailable(publicId);

        action(owner, card, "reactivate").andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/public/cards/{id}", publicId)).andExpect(status().isOk());

        action(owner, card, "archive").andExpect(status().isOk());
        expectUnavailable(publicId);
    }

    @Test
    void cardOfADeactivatedProfileIsNotExposed() throws Exception {
        String publicId = published(owner, createCard(owner, profileId)).get("publicId").asText();

        mockMvc.perform(post("/api/v1/profiles/{id}/deactivate", profileId).with(as(owner)));
        expectUnavailable(publicId);
        mockMvc.perform(post("/api/v1/profiles/{id}/activate", profileId).with(as(owner)));
        mockMvc.perform(get("/api/v1/public/cards/{id}", publicId)).andExpect(status().isOk());
    }

    @Test
    void publicUrlStaysValidWhenTheProfileIsEdited() throws Exception {
        String publicId = published(owner, createCard(owner, profileId)).get("publicId").asText();

        mockMvc.perform(put("/api/v1/profiles/{id}", profileId).with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Awa", "lastName", "Fall", "jobTitle", "CEO"))))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/profiles/{id}/slug", profileId).with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("slug", "awa-fall-" + UUID.randomUUID().toString().substring(0, 6)))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/public/cards/{id}", publicId)).andExpect(status().isOk());
    }

    @Test
    void unknownOrMalformedIdentifiersAreNotFound() throws Exception {
        expectUnavailable("abc");
        expectUnavailable("zzzzzzzzzzzzzzzzzz");
        // Tentative de traversée de chemin : rejetée par le pare-feu HTTP avant d'atteindre l'API.
        mockMvc.perform(get("/api/v1/public/cards/../../actuator/env")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/public/cards/alias/{alias}", "inconnu-" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/public/cards/alias/{alias}", "admin")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/public/cards/{id}", "ZZZZZZZZZZZZ")).andExpect(status().isUnauthorized());
    }

    private void expectUnavailable(String publicId) throws Exception {
        String body = mockMvc.perform(get("/api/v1/public/cards/{id}", publicId))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        assertThat(readJson(body).get("code")).isEqualTo(readJson(unavailableBody).get("code"));
        assertThat(readJson(body).get("detail")).isEqualTo(readJson(unavailableBody).get("detail"));
    }
}
