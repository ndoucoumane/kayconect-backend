package com.kayconnect.design;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Versions immuables et retrait : une carte conserve l'apparence de la version qu'elle utilise.
 */
class TemplateVersioningIT extends DesignTestSupport {

    private UserSummary admin;
    private UserSummary owner;
    private String key;
    private JsonNode card;

    @BeforeEach
    void createTemplateAndCard() throws Exception {
        admin = superAdmin();
        owner = createActiveUser();
        key = publishedTemplate(admin, "FREE");
        card = publishedCard(owner);
        applyDesign(owner, card, Map.of("templateKey", key)).andExpect(status().isOk());
    }

    @Test
    void newVersionDoesNotChangeExistingCardsUntilTheyUpgrade() throws Exception {
        addVersion("#7C3AED").andExpect(status().isCreated()).andExpect(jsonPath("$.latestVersion").value(2));

        cardDesign()
                .andExpect(jsonPath("$.templateVersion").value(1))
                .andExpect(jsonPath("$.upgradeAvailable").value(true))
                .andExpect(jsonPath("$.design.colors.primary").value("#0A66C2"));
        applyDesign(owner, card, Map.of("templateKey", key, "overrides", Map.of("layout", "BANNER")))
                .andExpect(jsonPath("$.templateVersion").value(1))
                .andExpect(jsonPath("$.design.layout").value("BANNER"));

        applyDesign(owner, card, Map.of("templateKey", key, "upgradeToLatest", true,
                        "overrides", Map.of("layout", "BANNER")))
                .andExpect(jsonPath("$.templateVersion").value(2))
                .andExpect(jsonPath("$.upgradeAvailable").value(false))
                .andExpect(jsonPath("$.design.colors.primary").value("#7C3AED"))
                .andExpect(jsonPath("$.design.layout").value("BANNER"));
    }

    @Test
    void retiredTemplateIsKeptByItsCardsButCannotBeChosenAgain() throws Exception {
        mockMvc.perform(post("/api/v1/platform/design/templates/{key}/retire", key).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRED"));

        mockMvc.perform(get("/api/v1/public/cards/{id}", card.get("publicId").asText()))
                .andExpect(jsonPath("$.design.templateKey").value(key));
        applyDesign(owner, card, Map.of("templateKey", key, "overrides", Map.of("layout", "CENTERED")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.design.layout").value("CENTERED"))
                .andExpect(jsonPath("$.upgradeAvailable").value(false));
        applyDesign(owner, card, Map.of("templateKey", key, "upgradeToLatest", true))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TEMPLATE_UNAVAILABLE"));

        UserSummary newcomer = createActiveUser();
        applyDesign(newcomer, publishedCard(newcomer), Map.of("templateKey", key))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TEMPLATE_UNAVAILABLE"));
        mockMvc.perform(get("/api/v1/design/templates").with(as(newcomer)))
                .andExpect(jsonPath("$[*].key").value(not(hasItem(key))));
        addVersion("#7C3AED").andExpect(jsonPath("$.code").value("TEMPLATE_RETIRED"));
    }

    @Test
    void defaultTemplateCannotBeRetired() throws Exception {
        mockMvc.perform(post("/api/v1/platform/design/templates/{key}/retire", "kayconnect-classic").with(as(admin)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DEFAULT_TEMPLATE_REQUIRED"));
    }

    @Test
    void administrationValidatesTemplates() throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("key", key, "name", "Doublon", "tier", "FREE",
                "displayOrder", 1, "design", DesignFixtures.lightJson()));
        mockMvc.perform(post("/api/v1/platform/design/templates").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEMPLATE_KEY_ALREADY_USED"));
        body.put("key", "Clé Invalide");
        mockMvc.perform(post("/api/v1/platform/design/templates").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(jsonPath("$.code").value("TEMPLATE_KEY_INVALID"));
        mockMvc.perform(put("/api/v1/platform/design/templates/{key}", key).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Renommé", "tier", "PREMIUM", "displayOrder", 5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renommé"))
                .andExpect(jsonPath("$.tier").value("PREMIUM"));
    }

    @Test
    void templateAdministrationIsReservedToSuperAdmins() throws Exception {
        UserSummary regular = createActiveUser();
        mockMvc.perform(get("/api/v1/platform/design/templates").with(as(regular)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLATFORM_ACCESS_DENIED"));
        mockMvc.perform(post("/api/v1/platform/design/templates/{key}/retire", key).with(as(regular)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/platform/design/templates").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status").value(hasItem("PUBLISHED")));
    }

    private org.springframework.test.web.servlet.ResultActions addVersion(String primary) throws Exception {
        Map<String, Object> design = new HashMap<>(DesignFixtures.lightJson());
        Map<String, Object> colors = new HashMap<>((Map<String, Object>) design.get("colors"));
        colors.put("primary", primary);
        design.put("colors", colors);
        return mockMvc.perform(post("/api/v1/platform/design/templates/{key}/versions", key).with(as(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("design", design))));
    }

    private org.springframework.test.web.servlet.ResultActions cardDesign() throws Exception {
        return mockMvc.perform(get("/api/v1/cards/{id}/design", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
    }
}
