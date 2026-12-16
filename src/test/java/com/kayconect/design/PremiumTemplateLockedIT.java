package com.kayconect.design;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.identity.UserSummary;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * Avec les modèles premium fermés (comportement attendu avant abonnement), ils restent visibles
 * mais ne peuvent pas être choisis.
 */
@TestPropertySource(properties = "kayconect.design.premium-open=false")
class PremiumTemplateLockedIT extends DesignTestSupport {

    @Test
    void premiumTemplatesAreVisibleButLocked() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = publishedCard(owner);

        mockMvc.perform(get("/api/v1/design/templates/{key}", "kayconect-nuit").with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessible").value(false));
        applyDesign(owner, card, Map.of("templateKey", "kayconect-nuit"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TEMPLATE_PREMIUM"));
        applyDesign(owner, card, Map.of("templateKey", "kayconect-classic"))
                .andExpect(status().isOk());
    }
}
