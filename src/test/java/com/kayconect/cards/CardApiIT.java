package com.kayconect.cards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.identity.UserStatus;
import com.kayconect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CardApiIT extends CardApiTestSupport {

    private UserSummary owner;
    private UUID profileId;

    @BeforeEach
    void createOwnerWithProfile() throws Exception {
        owner = createActiveUser();
        profileId = createProfile(owner);
    }

    @Test
    void createsADraftCardWithAPermanentOpaqueUrl() throws Exception {
        JsonNode card = readJson(createCardRequest(owner, profileId,
                        Map.of("label", " Salon Dakar 2026 ", "headline", "Solutions digitales pour PME"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.label").value("Salon Dakar 2026"))
                .andExpect(jsonPath("$.headline").value("Solutions digitales pour PME"))
                .andExpect(jsonPath("$.profileId").value(profileId.toString()))
                .andExpect(jsonPath("$.primary").value(true))
                .andExpect(jsonPath("$.alias").doesNotExist())
                .andReturn().getResponse().getContentAsString());

        String publicId = card.get("publicId").asText();
        assertThat(publicId).matches("^[0-9A-Za-z]{12}$");
        assertThat(card.get("permanentUrl").asText()).isEqualTo("https://kayconect.test/p/" + publicId);
        assertThat(createCard(owner, profileId).get("primary").asBoolean()).isFalse();
    }

    @Test
    void cardMustReferenceOneOfMyProfiles() throws Exception {
        UUID someoneElsesProfile = createProfile(createActiveUser());

        createCardRequest(owner, someoneElsesProfile, Map.of())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
        createCardRequest(owner, UUID.randomUUID(), Map.of())
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidData() throws Exception {
        createCardRequest(owner, profileId, Map.of("label", " ", "headline", "x".repeat(151)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(
                        org.hamcrest.Matchers.containsInAnyOrder("label", "headline")));
        createCardRequest(createUser(UserStatus.PENDING_VERIFICATION), profileId, Map.of())
                .andExpect(status().isForbidden());
    }

    @Test
    void numberOfNonArchivedCardsIsLimited() throws Exception {
        JsonNode first = createCard(owner, profileId);
        for (int i = 1; i < 5; i++) {
            createCard(owner, profileId);
        }

        createCardRequest(owner, profileId, Map.of())
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CARD_QUOTA_EXCEEDED"));
        action(owner, first, "duplicate").andExpect(jsonPath("$.code").value("CARD_QUOTA_EXCEEDED"));

        action(owner, first, "archive").andExpect(status().isOk());
        createCard(owner, profileId);
    }

    @Test
    void listsMyCardsPrimaryFirstWithFilters() throws Exception {
        UUID otherProfile = createProfile(owner);
        JsonNode first = createCard(owner, profileId);
        JsonNode second = createCard(owner, otherProfile);
        published(owner, second);
        action(owner, second, "make-primary").andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/cards").with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(second.get("id").asText()))
                .andExpect(jsonPath("$.content[1].id").value(first.get("id").asText()));
        mockMvc.perform(get("/api/v1/cards").param("status", "ACTIVE").with(as(owner)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(second.get("id").asText()));
        mockMvc.perform(get("/api/v1/cards").param("profileId", profileId.toString()).with(as(owner)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(first.get("id").asText()));
    }

    @Test
    void updatingPresentationOrProfileKeepsThePublicUrl() throws Exception {
        JsonNode card = createCard(owner, profileId);
        UUID otherProfile = createProfile(owner);

        mockMvc.perform(put("/api/v1/cards/{id}", card.get("id").asText()).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", otherProfile.toString(), "label", "Nouvelle carte",
                                "headline", "Nouvelle accroche"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileId").value(otherProfile.toString()))
                .andExpect(jsonPath("$.label").value("Nouvelle carte"))
                .andExpect(jsonPath("$.publicId").value(card.get("publicId").asText()))
                .andExpect(jsonPath("$.permanentUrl").value(card.get("permanentUrl").asText()));

        mockMvc.perform(put("/api/v1/cards/{id}", card.get("id").asText()).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", createProfile(createActiveUser()).toString(), "label", "X"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void archivedCardCannotBeModified() throws Exception {
        JsonNode card = createCard(owner, profileId);
        action(owner, card, "archive").andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/cards/{id}", card.get("id").asText()).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", profileId.toString(), "label", "X"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CARD_ARCHIVED"));
        mockMvc.perform(put("/api/v1/cards/{id}/alias", card.get("id").asText()).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("alias", "archivee-x"))))
                .andExpect(jsonPath("$.code").value("CARD_ARCHIVED"));
    }
}
