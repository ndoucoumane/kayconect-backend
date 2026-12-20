package com.elyscard.design;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.elyscard.identity.UserSummary;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Sur l'offre gratuite, les modèles premium restent visibles mais ne peuvent pas être choisis.
 */
class PremiumTemplateLockedIT extends DesignTestSupport {

    @Test
    void premiumTemplatesAreVisibleButLocked() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = publishedCard(owner);

        mockMvc.perform(get("/api/v1/design/templates/{key}", "elyscard-nuit").with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessible").value(false));
        applyDesign(owner, card, Map.of("templateKey", "elyscard-nuit"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TEMPLATE_PREMIUM"));
        applyDesign(owner, card, Map.of("templateKey", "elyscard-classic"))
                .andExpect(status().isOk());
    }
}
