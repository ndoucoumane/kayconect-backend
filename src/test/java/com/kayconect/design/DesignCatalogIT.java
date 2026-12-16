package com.kayconect.design;

import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.design.config.DesignConfig;
import com.kayconect.design.config.DesignValidator;
import com.kayconect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class DesignCatalogIT extends DesignTestSupport {

    @Test
    void catalogListsPublishedTemplatesWithTheirDesign() throws Exception {
        // La base est partagée entre les tests : les modèles initiaux sont recherchés par clé.
        mockMvc.perform(get("/api/v1/design/templates").with(as(createActiveUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.key == 'kayconect-classic')].tier").value("FREE"))
                .andExpect(jsonPath("$[?(@.key == 'kayconect-classic')].accessible").value(true))
                .andExpect(jsonPath("$[?(@.key == 'kayconect-classic')].design.colors.primary").value("#0A66C2"))
                .andExpect(jsonPath("$[?(@.key == 'kayconect-nuit')].tier").value("PREMIUM"))
                .andExpect(jsonPath("$[?(@.key == 'kayconect-nuit')].design.background.type").value("GRADIENT"))
                .andExpect(jsonPath("$[*].status").isEmpty());
    }

    @Test
    void seededTemplatesAreValidDesigns() throws Exception {
        for (String key : new String[] {"kayconect-classic", "kayconect-nuit"}) {
            String body = mockMvc.perform(get("/api/v1/design/templates/{key}", key).with(as(createActiveUser())))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            DesignValidator.validate(objectMapper.treeToValue(readJson(body).get("design"), DesignConfig.class));
        }
    }

    @Test
    void draftTemplatesAreNotInTheCatalog() throws Exception {
        UserSummary admin = superAdmin();
        String key = "brouillon-" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/v1/platform/design/templates").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("key", key, "name", "Brouillon", "tier", "FREE", "displayOrder", 1,
                                "design", DesignFixtures.lightJson()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"));

        mockMvc.perform(get("/api/v1/design/templates").with(as(createActiveUser())))
                .andExpect(jsonPath("$[*].key").value(not(hasItems(key))));
        mockMvc.perform(get("/api/v1/design/templates/{key}", key).with(as(createActiveUser())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEMPLATE_NOT_FOUND"));
    }

    @Test
    void previewAppliesAndValidatesWithoutSaving() throws Exception {
        UserSummary user = createActiveUser();

        JsonNode preview = readJson(mockMvc.perform(post("/api/v1/design/preview").with(as(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("templateKey", "kayconect-classic",
                                "overrides", Map.of("colors", Map.of("primary", "#7c3aed"), "layout", "BANNER")))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        org.assertj.core.api.Assertions.assertThat(preview.at("/colors/primary").asText()).isEqualTo("#7C3AED");
        org.assertj.core.api.Assertions.assertThat(preview.at("/layout").asText()).isEqualTo("BANNER");

        mockMvc.perform(post("/api/v1/design/preview").with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("templateKey", "kayconect-classic",
                                "overrides", Map.of("colors", Map.of("text", "#F0F0F0"))))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DESIGN"));
        mockMvc.perform(post("/api/v1/design/preview").with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("templateKey", "kayconect-classic",
                                "overrides", Map.of("typography", Map.of("headingFont", "Comic Sans"))))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/design/templates")).andExpect(status().isUnauthorized());
    }
}
