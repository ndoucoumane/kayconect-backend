package com.kayconect.cards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class CardPrimaryAndDuplicateIT extends CardApiTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UserSummary owner;
    private UUID profileId;

    @BeforeEach
    void createOwnerWithProfile() throws Exception {
        owner = createActiveUser();
        profileId = createProfile(owner);
    }

    @Test
    void onlyOneCardIsPrimary() throws Exception {
        JsonNode first = createCard(owner, profileId);
        JsonNode second = createCard(owner, profileId);

        action(owner, second, "make-primary")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primary").value(true));

        assertThat(primaryCardIds()).containsExactly(second.get("id").asText());
        action(owner, first, "make-primary").andExpect(jsonPath("$.primary").value(true));
        action(owner, first, "make-primary").andExpect(jsonPath("$.primary").value(true));
        assertThat(primaryCardIds()).containsExactly(first.get("id").asText());
    }

    @Test
    void archivingThePrimaryCardLeavesNoPrimaryUntilANewOneIsChosen() throws Exception {
        JsonNode first = createCard(owner, profileId);
        JsonNode second = createCard(owner, profileId);

        action(owner, first, "archive").andExpect(status().isOk());

        assertThat(primaryCardIds()).isEmpty();
        action(owner, second, "make-primary").andExpect(status().isOk());
        assertThat(primaryCardIds()).containsExactly(second.get("id").asText());
    }

    @Test
    void duplicationCreatesANewDraftWithItsOwnUrl() throws Exception {
        JsonNode source = published(owner, createCard(owner, profileId,
                Map.of("label", "Carte salon", "headline", "Accroche", "alias", "dup-" + UUID.randomUUID().toString().substring(0, 8))));

        JsonNode copy = readJson(action(owner, source, "duplicate")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.label").value("Carte salon (copie)"))
                .andExpect(jsonPath("$.headline").value("Accroche"))
                .andExpect(jsonPath("$.profileId").value(profileId.toString()))
                .andExpect(jsonPath("$.alias").doesNotExist())
                .andExpect(jsonPath("$.primary").value(false))
                .andReturn().getResponse().getContentAsString());

        assertThat(copy.get("id").asText()).isNotEqualTo(source.get("id").asText());
        assertThat(copy.get("publicId").asText()).isNotEqualTo(source.get("publicId").asText());
    }

    @Test
    void archivedCardCanBeDuplicatedToStartAgain() throws Exception {
        JsonNode card = createCard(owner, profileId, Map.of("label", "x".repeat(100)));
        action(owner, card, "archive").andExpect(status().isOk());

        action(owner, card, "duplicate")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.label").value("x".repeat(92) + " (copie)"));
    }

    private java.util.List<String> primaryCardIds() {
        return jdbcTemplate.queryForList(
                "select id::text from digital_cards where owner_user_id = ? and is_primary", String.class, owner.id());
    }
}
