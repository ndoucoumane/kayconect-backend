package com.elyscard.physicalcards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.elyscard.identity.UserSummary;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Carte NFC incluse dans les offres Basic, Pro et Elite : accordée au paiement, commandée
 * gratuitement une seule fois, puis fabriquée comme une commande payée.
 */
class IncludedCardIT extends PhysicalCardTestSupport {

    @Test
    void aPaidOfferGrantsItsCardWhichIsOrderedOnceForFree() throws Exception {
        UserSummary admin = superAdmin();
        restock(admin, "PVC_NFC", 5).andExpect(status().isCreated());
        UserSummary customer = createActiveUser();
        JsonNode card = personalCard(customer);

        subscribe(customer, null, "BASIC", null);
        JsonNode included = readJson(mockMvc.perform(get("/api/v1/card-orders/included-cards").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].product.code").value("PVC_NFC"))
                .andExpect(jsonPath("$[0].planName").value("Basic"))
                .andReturn().getResponse().getContentAsString()).get(0);
        String grantId = included.get("id").asText();

        UserSummary stranger = createActiveUser();
        includedOrderRequest(stranger, grantId, personalCard(stranger)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INCLUDED_CARD_NOT_FOUND"));

        int stockBefore = stockOf(admin, "PVC_NFC");
        JsonNode order = created(includedOrderRequest(customer, grantId, card));
        assertThat(order.get("status").asText()).isEqualTo("PAID");
        assertThat(order.get("included").asBoolean()).isTrue();
        assertThat(order.get("itemsAmount").asLong()).isZero();
        assertThat(order.get("deliveryFee").asLong()).isZero();
        assertThat(order.get("totalAmount").asLong()).isZero();
        assertThat(order.get("invoiceId")).isNull();
        assertThat(order.at("/items/0/productCode").asText()).isEqualTo("PVC_NFC");
        assertThat(order.at("/items/0/quantity").asInt()).isEqualTo(1);
        assertThat(order.get("physicalCards")).hasSize(1);
        assertThat(stockOf(admin, "PVC_NFC")).isEqualTo(stockBefore - 1);

        mockMvc.perform(get("/api/v1/card-orders/included-cards").with(as(customer)))
                .andExpect(jsonPath("$.length()").value(0));
        includedOrderRequest(customer, grantId, card).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INCLUDED_CARD_ALREADY_ORDERED"));
        mockMvc.perform(post("/api/v1/platform/card-orders/{id}/refund", order.get("id").asText()).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of())))
                .andExpect(jsonPath("$.code").value("ORDER_NOT_REFUNDABLE"));

        // Renouvellement aux mêmes conditions : pas de nouvelle carte.
        subscribe(customer, null, "BASIC", null);
        mockMvc.perform(get("/api/v1/card-orders/included-cards").with(as(customer)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aTrialOrTheFreeOfferGrantsNoCard() throws Exception {
        UserSummary free = createActiveUser();
        mockMvc.perform(get("/api/v1/card-orders/included-cards").with(as(free)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        UserSummary trial = createActiveUser();
        mockMvc.perform(post("/api/v1/subscriptions/me/trial").with(as(trial)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("planCode", "PRO"))))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/card-orders/included-cards").with(as(trial)))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/v1/card-orders/included-cards")).andExpect(status().isUnauthorized());
    }

    private ResultActions includedOrderRequest(UserSummary actor, String grantId, JsonNode digitalCard)
            throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("digitalCardId", digitalCard.get("id").asText(),
                "fulfillment", "DELIVERY", "deliveryZoneCode", "DAKAR", "recipientName", "Awa Diop",
                "recipientPhone", "+221771234567", "addressLine", "12 rue Carnot", "city", "Dakar",
                "countryCode", "SN"));
        return mockMvc.perform(post("/api/v1/card-orders/included-cards/{id}", grantId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }
}
