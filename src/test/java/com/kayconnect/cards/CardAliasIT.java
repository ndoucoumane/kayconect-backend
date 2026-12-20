package com.kayconnect.cards;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class CardAliasIT extends CardApiTestSupport {

    private UserSummary owner;
    private UUID profileId;

    @BeforeEach
    void createOwnerWithProfile() throws Exception {
        owner = createActiveUser();
        profileId = createProfile(owner);
    }

    @Test
    void aliasIsOptionalUniqueAndValidated() throws Exception {
        String alias = uniqueAlias();
        JsonNode card = createCard(owner, profileId, Map.of("alias", alias));
        org.assertj.core.api.Assertions.assertThat(card.get("aliasUrl").asText())
                .isEqualTo("https://kayconnect.test/c/" + alias);

        UserSummary other = createActiveUser();
        createCardRequest(other, createProfile(other), Map.of("alias", alias))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALIAS_ALREADY_USED"));
        changeAlias(card, "login").andExpect(jsonPath("$.code").value("ALIAS_RESERVED"));
        changeAlias(card, "Awa Diop").andExpect(jsonPath("$.code").value("ALIAS_INVALID"));
    }

    @Test
    void aliasCanBeChangedOrRemovedWithoutTouchingThePermanentUrl() throws Exception {
        JsonNode card = createCard(owner, profileId, Map.of("alias", uniqueAlias()));
        String newAlias = uniqueAlias();

        changeAlias(card, newAlias)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alias").value(newAlias))
                .andExpect(jsonPath("$.publicId").value(card.get("publicId").asText()));
        availability(card.get("alias").asText()).andExpect(jsonPath("$.available").value(true));
        availability(newAlias)
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("TAKEN"));
        availability("api").andExpect(jsonPath("$.reason").value("RESERVED"));

        mockMvc.perform(delete("/api/v1/cards/{id}/alias", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alias").doesNotExist())
                .andExpect(jsonPath("$.aliasUrl").doesNotExist());
        availability(newAlias).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void archivingReleasesTheAlias() throws Exception {
        String alias = uniqueAlias();
        JsonNode card = createCard(owner, profileId, Map.of("alias", alias));

        action(owner, card, "archive")
                .andExpect(jsonPath("$.alias").doesNotExist());

        UserSummary other = createActiveUser();
        createCard(other, createProfile(other), Map.of("alias", alias));
    }

    private ResultActions changeAlias(JsonNode card, String alias) throws Exception {
        return mockMvc.perform(put("/api/v1/cards/{id}/alias", card.get("id").asText()).with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("alias", alias))));
    }

    private ResultActions availability(String alias) throws Exception {
        return mockMvc.perform(get("/api/v1/cards/alias-availability").param("alias", alias).with(as(owner)))
                .andExpect(status().isOk());
    }

    private static String uniqueAlias() {
        return "carte-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
