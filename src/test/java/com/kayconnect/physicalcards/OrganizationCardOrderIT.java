package com.kayconnect.physicalcards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Commandes d'organisation : réservées à BILLING_MANAGE, pour les cartes de l'organisation seulement.
 */
class OrganizationCardOrderIT extends PhysicalCardTestSupport {

    @Test
    void anOwnerOrdersCardsForTheOrganizationsCards() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 10000, 20);
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        JsonNode card = organizationCard(owner, organizationId);

        Map<String, Object> body = deliveryOrder(List.of(item(product, 5, card)));
        body.put("organizationId", organizationId.toString());
        JsonNode order = order(owner, body);
        assertThat(order.get("organizationId").asText()).isEqualTo(organizationId.toString());
        ok(confirmRequest(admin, order));

        mockMvc.perform(get("/api/v1/card-orders").param("organizationId", organizationId.toString()).with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/card-orders").with(as(owner))).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/physical-cards").param("organizationId", organizationId.toString()).with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(5));
        mockMvc.perform(get("/api/v1/invoices").param("organizationId", organizationId.toString()).with(as(owner)))
                .andExpect(jsonPath("$.content[?(@.sourceType == 'CARD_ORDER')].totalAmount").value(51000));
    }

    @Test
    void organizationOrdersRequireBillingPermissionAndTheOrganizationsOwnCards() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 10000, 20);
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        JsonNode card = organizationCard(owner, organizationId);
        UserSummary organizationAdmin = createActiveUser();
        addMember(owner, organizationId, organizationAdmin, OrganizationRole.ORGANIZATION_ADMIN);

        Map<String, Object> body = pickupOrder(List.of(item(product, 1, card)));
        body.put("organizationId", organizationId.toString());
        orderRequest(organizationAdmin, body).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
        orderRequest(createActiveUser(), body).andExpect(status().isNotFound());

        JsonNode order = order(owner, body);
        mockMvc.perform(get("/api/v1/card-orders/{id}", order.get("id").asText()).with(as(organizationAdmin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/physical-cards").param("organizationId", organizationId.toString())
                        .with(as(organizationAdmin)))
                .andExpect(status().isForbidden());

        UserSummary otherOwner = createActiveUser();
        UUID otherOrganization = createOrganization(otherOwner);
        Map<String, Object> foreignCard = pickupOrder(List.of(item(product, 1, card)));
        foreignCard.put("organizationId", otherOrganization.toString());
        orderRequest(otherOwner, foreignCard).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"));
        orderRequest(owner, pickupOrder(List.of(item(product, 1, card)))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"));
        assertThat(stockOf(admin, product)).isEqualTo(19);
    }
}
