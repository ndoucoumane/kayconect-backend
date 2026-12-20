package com.kayconnect.design;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CardDesignIT extends DesignTestSupport {

    private UserSummary owner;
    private JsonNode card;

    @BeforeEach
    void createCard() throws Exception {
        owner = createProUser();
        card = publishedCard(owner);
    }

    @Test
    void cardWithoutChosenDesignUsesTheDefaultTemplate() throws Exception {
        mockMvc.perform(get("/api/v1/cards/{id}/design", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateKey").value("kayconnect-classic"))
                .andExpect(jsonPath("$.customized").value(false))
                .andExpect(jsonPath("$.design.layout").value("CLASSIC"));
        mockMvc.perform(get("/api/v1/public/cards/{id}", card.get("publicId").asText()))
                .andExpect(jsonPath("$.design.templateKey").value("kayconnect-classic"))
                .andExpect(jsonPath("$.design.templateVersion").value(1))
                .andExpect(jsonPath("$.design.config.colors.primary").value("#0A66C2"));
    }

    @Test
    void choosesATemplateAndCustomizesIt() throws Exception {
        applyDesign(owner, card, Map.of("templateKey", "kayconnect-nuit", "overrides", Map.of(
                        "colors", Map.of("primary", "#22C55E"),
                        "buttons", Map.of("shape", "SQUARE", "style", "SOFT"),
                        "sections", List.of(
                                Map.of("type", "BIO", "visible", true), Map.of("type", "CONTACT_ACTIONS", "visible", true),
                                Map.of("type", "SOCIAL_LINKS", "visible", true), Map.of("type", "LINKS", "visible", false),
                                Map.of("type", "PORTFOLIO", "visible", true), Map.of("type", "DOCUMENTS", "visible", true)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateKey").value("kayconnect-nuit"))
                .andExpect(jsonPath("$.templateTier").value("PREMIUM"))
                .andExpect(jsonPath("$.customized").value(true))
                .andExpect(jsonPath("$.overrides.colors.primary").value("#22C55E"))
                .andExpect(jsonPath("$.design.colors.primary").value("#22C55E"))
                .andExpect(jsonPath("$.design.colors.background").value("#0B1120"))
                .andExpect(jsonPath("$.design.buttons.shape").value("SQUARE"))
                .andExpect(jsonPath("$.design.sections[0].type").value("BIO"))
                .andExpect(jsonPath("$.design.sections[3].visible").value(false));

        mockMvc.perform(get("/api/v1/public/cards/{id}", card.get("publicId").asText()))
                .andExpect(jsonPath("$.design.templateKey").value("kayconnect-nuit"))
                .andExpect(jsonPath("$.design.config.colors.primary").value("#22C55E"))
                .andExpect(jsonPath("$.design.config.theme").value("DARK"));
    }

    @Test
    void invalidDesignsAreRejectedAndNothingIsSaved() throws Exception {
        applyDesign(owner, card, Map.of("templateKey", "kayconnect-classic",
                        "overrides", Map.of("colors", Map.of("text", "#EEEEEE"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DESIGN"));
        applyDesign(owner, card, Map.of("templateKey", "kayconnect-classic",
                        "overrides", Map.of("sections", List.of(Map.of("type", "BIO", "visible", true)))))
                .andExpect(jsonPath("$.code").value("INVALID_DESIGN"));
        applyDesign(owner, card, Map.of("templateKey", "kayconnect-classic",
                        "overrides", Map.of("background", Map.of("type", "IMAGE", "url", "https://evil.test/x.png"))))
                .andExpect(status().isBadRequest());
        applyDesign(owner, card, Map.of("templateKey", "inexistant"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEMPLATE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/cards/{id}/design", card.get("id").asText()).with(as(owner)))
                .andExpect(jsonPath("$.customized").value(false));
    }

    @Test
    void resetReturnsToTheDefaultTemplate() throws Exception {
        applyDesign(owner, card, Map.of("templateKey", "kayconnect-nuit")).andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/cards/{id}/design", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateKey").value("kayconnect-classic"))
                .andExpect(jsonPath("$.customized").value(false));
    }

    @Test
    void archivedCardDesignCannotChange() throws Exception {
        mockMvc.perform(post("/api/v1/cards/{id}/archive", card.get("id").asText()).with(as(owner)));

        applyDesign(owner, card, Map.of("templateKey", "kayconnect-nuit"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CARD_ARCHIVED"));
        mockMvc.perform(get("/api/v1/cards/{id}/design", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
    }

    @Test
    void anotherUsersCardDesignIsInaccessible() throws Exception {
        UserSummary intruder = createProUser();
        String id = card.get("id").asText();

        mockMvc.perform(get("/api/v1/cards/{id}/design", id).with(as(intruder))).andExpect(status().isNotFound());
        applyDesign(intruder, card, Map.of("templateKey", "kayconnect-nuit")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/cards/{id}/design", id).with(as(intruder))).andExpect(status().isNotFound());
    }
}
