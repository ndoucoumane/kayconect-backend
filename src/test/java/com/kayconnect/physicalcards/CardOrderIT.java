package com.kayconnect.physicalcards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.mailing.MailMessage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Commande côté client : montants figés, réservation du stock, validations et annulation.
 */
class CardOrderIT extends PhysicalCardTestSupport {

    @Test
    void anOrderFreezesItsAmountsReservesStockAndSendsPaymentInstructions() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 10000, 10);
        UserSummary customer = createActiveUser();
        JsonNode card = personalCard(customer);
        Map<String, Object> line = item(product, 3, card);
        line.put("printedName", "Awa Diop");
        line.put("printedTitle", "Directrice commerciale");

        JsonNode order = order(customer, deliveryOrder(List.of(line)));

        assertThat(order.get("reference").asText()).matches("CMD-[2-9A-HJ-NP-Z]{8}");
        assertThat(order.get("status").asText()).isEqualTo("PENDING_PAYMENT");
        assertThat(order.get("itemsAmount").asLong()).isEqualTo(30000);
        assertThat(order.get("deliveryFee").asLong()).isEqualTo(1000);
        assertThat(order.get("totalAmount").asLong()).isEqualTo(31000);
        assertThat(order.get("deliveryZoneName").asText()).isEqualTo("Dakar");
        assertThat(order.get("provider").asText()).isEqualTo("MANUAL");
        assertThat(order.get("instructions").asText()).contains(order.get("reference").asText()).contains("31 000");
        assertThat(order.at("/items/0/printedTitle").asText()).isEqualTo("Directrice commerciale");
        assertThat(order.at("/history/0/status").asText()).isEqualTo("PENDING_PAYMENT");
        assertThat(order.get("physicalCards")).isEmpty();
        assertThat(stockOf(admin, product)).isEqualTo(7);
        mockMvc.perform(get("/api/v1/platform/card-products/{code}/stock-movements", product).with(as(admin)))
                .andExpect(jsonPath("$.content[0].kind").value("RESERVATION"))
                .andExpect(jsonPath("$.content[0].quantity").value(-3))
                .andExpect(jsonPath("$.content[0].orderId").value(order.get("id").asText()));

        MailMessage mail = mailer.lastSentTo(customer.email()).orElseThrow();
        assertThat(mail.subject()).contains(order.get("reference").asText());
        assertThat(mail.text()).contains("31 000 XOF");

        mockMvc.perform(get("/api/v1/card-orders").with(as(customer)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].reference").value(order.get("reference").asText()))
                .andExpect(jsonPath("$.content[0].items").doesNotExist());
    }

    @Test
    void anOrderBeyondTheAvailableStockIsRefusedWithoutReservingAnything() throws Exception {
        UserSummary admin = superAdmin();
        String scarce = stockedProduct(admin, 5000, 2);
        String plenty = stockedProduct(admin, 5000, 10);
        UserSummary customer = createActiveUser();
        JsonNode card = personalCard(customer);

        orderRequest(customer, deliveryOrder(List.of(item(plenty, 5, card), item(scarce, 3, card))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("OUT_OF_STOCK"));
        assertThat(stockOf(admin, plenty)).isEqualTo(10);
        assertThat(stockOf(admin, scarce)).isEqualTo(2);

        order(customer, deliveryOrder(List.of(item(scarce, 1, card), item(scarce, 1, card))));
        assertThat(stockOf(admin, scarce)).isZero();
        orderRequest(customer, pickupOrder(List.of(item(scarce, 1, card))))
                .andExpect(jsonPath("$.code").value("OUT_OF_STOCK"));
    }

    @Test
    void ordersAreValidated() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 10);
        UserSummary customer = createActiveUser();
        JsonNode card = personalCard(customer);

        Map<String, Object> noAddress = deliveryOrder(List.of(item(product, 1, card)));
        noAddress.remove("addressLine");
        orderRequest(customer, noAddress).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DELIVERY_ADDRESS_REQUIRED"));
        Map<String, Object> noZone = deliveryOrder(List.of(item(product, 1, card)));
        noZone.remove("deliveryZoneCode");
        orderRequest(customer, noZone).andExpect(jsonPath("$.code").value("DELIVERY_ZONE_REQUIRED"));
        Map<String, Object> unknownZone = deliveryOrder(List.of(item(product, 1, card)));
        unknownZone.put("deliveryZoneCode", "MARS");
        orderRequest(customer, unknownZone).andExpect(jsonPath("$.code").value("DELIVERY_ZONE_NOT_AVAILABLE"));
        Map<String, Object> pickupWithZone = pickupOrder(List.of(item(product, 1, card)));
        pickupWithZone.put("deliveryZoneCode", "DAKAR");
        orderRequest(customer, pickupWithZone).andExpect(jsonPath("$.code").value("DELIVERY_ZONE_NOT_EXPECTED"));
        orderRequest(customer, pickupOrder(List.of(item("UNKNOWN", 1, card))))
                .andExpect(jsonPath("$.code").value("CARD_PRODUCT_NOT_AVAILABLE"));
        orderRequest(customer, pickupOrder(List.of(item(product, 0, card)))).andExpect(status().isBadRequest());
        orderRequest(customer, pickupOrder(List.of(item(product, 101, card)))).andExpect(status().isBadRequest());
        orderRequest(customer, pickupOrder(List.of()))
                .andExpect(status().isBadRequest());
        Map<String, Object> badPhone = pickupOrder(List.of(item(product, 1, card)));
        badPhone.put("recipientPhone", "771234567");
        orderRequest(customer, badPhone).andExpect(status().isBadRequest());
        Map<String, Object> unknownProvider = pickupOrder(List.of(item(product, 1, card)));
        unknownProvider.put("paymentProvider", "unknown");
        orderRequest(customer, unknownProvider).andExpect(jsonPath("$.code").value("PAYMENT_PROVIDER_NOT_FOUND"));

        assertThat(stockOf(admin, product)).isEqualTo(10);
    }

    @Test
    void onlyTheCustomersOwnNonArchivedCardsCanBePrinted() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 10);
        UserSummary customer = createActiveUser();
        JsonNode othersCard = personalCard(createActiveUser());

        orderRequest(customer, pickupOrder(List.of(item(product, 1, othersCard))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"));

        JsonNode card = personalCard(customer);
        mockMvc.perform(post("/api/v1/cards/{id}/archive", card.get("id").asText()).with(as(customer)))
                .andExpect(status().isOk());
        orderRequest(customer, pickupOrder(List.of(item(product, 1, card))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CARD_ARCHIVED"));
        assertThat(stockOf(admin, product)).isEqualTo(10);
    }

    @Test
    void cancelingAnUnpaidOrderReleasesItsStock() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 10);
        UserSummary customer = createActiveUser();
        JsonNode order = order(customer, pickupOrder(List.of(item(product, 4, personalCard(customer)))));
        assertThat(stockOf(admin, product)).isEqualTo(6);

        mockMvc.perform(post("/api/v1/card-orders/{id}/cancel", order.get("id").asText()).with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.instructions").doesNotExist())
                .andExpect(jsonPath("$.history[1].status").value("CANCELED"));
        assertThat(stockOf(admin, product)).isEqualTo(10);
        mockMvc.perform(get("/api/v1/platform/card-products/{code}/stock-movements", product).with(as(admin)))
                .andExpect(jsonPath("$.content[0].kind").value("RELEASE"))
                .andExpect(jsonPath("$.content[0].quantity").value(4));

        mockMvc.perform(post("/api/v1/card-orders/{id}/cancel", order.get("id").asText()).with(as(customer)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_PENDING"));
        confirmRequest(admin, order).andExpect(jsonPath("$.code").value("ORDER_NOT_PENDING"));
        assertThat(stockOf(admin, product)).isEqualTo(10);
    }

    @Test
    void ordersAreIsolatedBetweenCustomers() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 10);
        UserSummary customer = createActiveUser();
        JsonNode order = order(customer, pickupOrder(List.of(item(product, 1, personalCard(customer)))));
        UserSummary intruder = createActiveUser();

        mockMvc.perform(get("/api/v1/card-orders/{id}", order.get("id").asText()).with(as(intruder)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CARD_ORDER_NOT_FOUND"));
        mockMvc.perform(post("/api/v1/card-orders/{id}/cancel", order.get("id").asText()).with(as(intruder)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/card-orders").with(as(intruder))).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/platform/card-orders").with(as(customer))).andExpect(status().isForbidden());
        confirmRequest(customer, order).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/card-orders").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        assertThat(stockOf(admin, product)).isEqualTo(9);
    }
}
