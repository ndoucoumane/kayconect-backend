package com.kayconnect.physicalcards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Catalogue des supports (matière × technologie), stock et zones de livraison.
 */
class CardCatalogIT extends PhysicalCardTestSupport {

    @Test
    void thePublicCatalogOffersMaterialsAndTechnologiesWithoutExposingStock() throws Exception {
        JsonNode products = readJson(mockMvc.perform(get("/api/v1/public/card-products"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        Map<String, JsonNode> byCode = new HashMap<>();
        products.forEach(product -> byCode.put(product.get("code").asText(), product));

        assertThat(byCode).containsKeys("PVC_QR", "PVC_NFC", "PREMIUM_QR", "PREMIUM_NFC", "METAL_NFC");
        assertThat(byCode.get("PVC_QR").get("unitPrice").asLong()).isEqualTo(5000);
        assertThat(byCode.get("PVC_QR").get("technology").asText()).isEqualTo("QR_ONLY");
        assertThat(byCode.get("METAL_NFC").get("material").asText()).isEqualTo("METAL");
        assertThat(byCode.get("METAL_NFC").get("unitPrice").asLong()).isEqualTo(35000);
        assertThat(byCode.get("PVC_NFC").has("inStock")).isTrue();
        assertThat(byCode.get("PVC_NFC").has("stockQuantity")).isFalse();

        mockMvc.perform(get("/api/v1/public/delivery-zones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'DAKAR')].fee").value(1000))
                .andExpect(jsonPath("$[?(@.code == 'SENEGAL')].fee").value(3000));
    }

    @Test
    void theAdministrationManagesProductsAndZones() throws Exception {
        UserSummary admin = superAdmin();
        String code = stockedProduct(admin, 7000, 0);
        mockMvc.perform(get("/api/v1/public/card-products"))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].inStock").value(false));

        mockMvc.perform(put("/api/v1/platform/card-products/{code}", code).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Carte retirée", "unitPrice", 8000, "available", false,
                                "displayOrder", 99))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPrice").value(8000))
                .andExpect(jsonPath("$.available").value(false));
        JsonNode publicProducts = readJson(mockMvc.perform(get("/api/v1/public/card-products"))
                .andReturn().getResponse().getContentAsString());
        assertThat(publicProducts.findValuesAsText("code")).doesNotContain(code);

        mockMvc.perform(post("/api/v1/platform/card-products").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", code, "material", "PVC", "technology", "NFC",
                                "settings", Map.of("name", "Doublon", "unitPrice", 1000, "available", true,
                                        "displayOrder", 1)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CARD_PRODUCT_CODE_TAKEN"));

        mockMvc.perform(post("/api/v1/platform/delivery-zones").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", code, "settings", Map.of("name", "Thiès", "fee", 2000,
                                "available", true, "displayOrder", 15)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fee").value(2000));
        mockMvc.perform(put("/api/v1/platform/delivery-zones/{code}", code).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Thiès", "fee", 2500, "available", false, "displayOrder", 15))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
        JsonNode zones = readJson(mockMvc.perform(get("/api/v1/public/delivery-zones"))
                .andReturn().getResponse().getContentAsString());
        assertThat(zones.findValuesAsText("code")).doesNotContain(code);
    }

    @Test
    void stockChangesOnlyThroughRecordedMovements() throws Exception {
        UserSummary admin = superAdmin();
        String code = stockedProduct(admin, 5000, 0);

        restock(admin, code, 50).andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("RESTOCK"))
                .andExpect(jsonPath("$.stockAfter").value(50));
        mockMvc.perform(post("/api/v1/platform/card-products/{code}/stock-movements", code).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("kind", "ADJUSTMENT", "quantity", -3, "note", "Cartes abîmées"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stockAfter").value(47));
        assertThat(stockOf(admin, code)).isEqualTo(47);

        mockMvc.perform(post("/api/v1/platform/card-products/{code}/stock-movements", code).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("kind", "ADJUSTMENT", "quantity", -48))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("OUT_OF_STOCK"));
        restock(admin, code, -5).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("STOCK_MOVEMENT_INVALID"));
        mockMvc.perform(post("/api/v1/platform/card-products/{code}/stock-movements", code).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("kind", "RESERVATION", "quantity", -1))))
                .andExpect(status().isUnprocessableEntity());
        assertThat(stockOf(admin, code)).isEqualTo(47);

        mockMvc.perform(get("/api/v1/platform/card-products/{code}/stock-movements", code).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].quantity").value(-3))
                .andExpect(jsonPath("$.content[0].createdBy").value(admin.id().toString()));
    }

    @Test
    void catalogueAdministrationIsReservedToThePlatform() throws Exception {
        UserSummary user = createActiveUser();
        mockMvc.perform(get("/api/v1/platform/card-products").with(as(user))).andExpect(status().isForbidden());
        restock(user, "PVC_QR", 10).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/platform/delivery-zones/DAKAR").with(as(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Dakar", "fee", 0, "available", true, "displayOrder", 10))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/platform/card-products")).andExpect(status().isUnauthorized());
    }
}
