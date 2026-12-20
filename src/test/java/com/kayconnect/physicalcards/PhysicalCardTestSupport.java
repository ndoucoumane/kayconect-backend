package com.kayconnect.physicalcards;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

public abstract class PhysicalCardTestSupport extends ApiIntegrationTest {

    protected UserSummary superAdmin() {
        return userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);
    }

    /** Carte numérique personnelle publiée. */
    protected JsonNode personalCard(UserSummary owner) throws Exception {
        String profileId = created(mockMvc.perform(post("/api/v1/profiles").with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("firstName", "Awa", "lastName", "Diop")))))
                .get("id").asText();
        JsonNode card = created(mockMvc.perform(post("/api/v1/cards").with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("profileId", profileId, "label", "Carte")))));
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
        return card;
    }

    /** Carte numérique d'entreprise. */
    protected JsonNode organizationCard(UserSummary owner, UUID organizationId) throws Exception {
        String profileId = created(mockMvc.perform(post("/api/v1/organizations/{id}/profiles", organizationId)
                .with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("firstName", "Moussa", "lastName", "Sow"))))).get("id").asText();
        return created(mockMvc.perform(post("/api/v1/organizations/{id}/cards", organizationId).with(as(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("profileId", profileId, "label", "Carte salarié")))));
    }

    /**
     * Support dédié au test (stock isolé des autres tests), proposé au prix donné et réapprovisionné.
     *
     * @return code du support
     */
    protected String stockedProduct(UserSummary admin, long unitPrice, int stock) throws Exception {
        String code = "T_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        mockMvc.perform(post("/api/v1/platform/card-products").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", code, "material", "PVC", "technology", "NFC",
                                "settings", Map.of("name", "Carte test " + code, "unitPrice", unitPrice,
                                        "available", true, "displayOrder", 99)))))
                .andExpect(status().isCreated());
        if (stock > 0) {
            restock(admin, code, stock);
        }
        return code;
    }

    protected ResultActions restock(UserSummary admin, String code, int quantity) throws Exception {
        return mockMvc.perform(post("/api/v1/platform/card-products/{code}/stock-movements", code).with(as(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("kind", "RESTOCK", "quantity", quantity, "note", "Livraison fournisseur"))));
    }

    protected int stockOf(UserSummary admin, String code) throws Exception {
        JsonNode products = readJson(mockMvc.perform(get("/api/v1/platform/card-products").with(as(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        for (JsonNode product : products) {
            if (product.get("code").asText().equals(code)) {
                return product.get("stockQuantity").asInt();
            }
        }
        throw new IllegalArgumentException("Unknown product " + code);
    }

    protected static Map<String, Object> item(String productCode, int quantity, JsonNode digitalCard) {
        return new HashMap<>(Map.of("productCode", productCode, "quantity", quantity,
                "digitalCardId", digitalCard.get("id").asText()));
    }

    /** Commande livrée à Dakar (forfait 1 000 XOF). */
    protected static Map<String, Object> deliveryOrder(List<Map<String, Object>> items) {
        return new HashMap<>(Map.of("items", items, "fulfillment", "DELIVERY", "deliveryZoneCode", "DAKAR",
                "recipientName", "Awa Diop", "recipientPhone", "+221771234567",
                "addressLine", "12 rue Carnot", "city", "Dakar", "countryCode", "SN"));
    }

    protected static Map<String, Object> pickupOrder(List<Map<String, Object>> items) {
        return new HashMap<>(Map.of("items", items, "fulfillment", "PICKUP", "recipientName", "Awa Diop",
                "recipientPhone", "+221771234567"));
    }

    protected ResultActions orderRequest(UserSummary actor, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/v1/card-orders").with(as(actor)).contentType(MediaType.APPLICATION_JSON)
                .content(json(body)));
    }

    protected JsonNode order(UserSummary actor, Map<String, Object> body) throws Exception {
        return created(orderRequest(actor, body));
    }

    protected ResultActions confirmRequest(UserSummary admin, JsonNode order) throws Exception {
        return mockMvc.perform(post("/api/v1/platform/card-orders/{id}/confirm-payment", order.get("id").asText())
                .with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("providerReference", "WAVE-T123"))));
    }

    protected ResultActions advanceRequest(UserSummary admin, JsonNode order, Map<String, Object> body)
            throws Exception {
        return mockMvc.perform(post("/api/v1/platform/card-orders/{id}/status", order.get("id").asText())
                .with(as(admin)).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected JsonNode ok(ResultActions actions) throws Exception {
        return readJson(actions.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    protected JsonNode created(ResultActions actions) throws Exception {
        return readJson(actions.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }
}
