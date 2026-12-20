package com.kayconnect.analytics;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class OrganizationAnalyticsIT extends AnalyticsTestSupport {

    private UserSummary owner;
    private UserSummary manager;
    private UserSummary seller;
    private UserSummary otherSeller;
    private UUID organizationId;
    private JsonNode sellerCard;
    private JsonNode otherCard;

    @BeforeEach
    void createOrganization() throws Exception {
        owner = createActiveUser();
        manager = createActiveUser();
        seller = createActiveUser();
        otherSeller = createActiveUser();
        organizationId = createOrganization(owner);
        addMember(owner, organizationId, manager, OrganizationRole.MANAGER);
        UUID sellerMembership = addMember(owner, organizationId, seller, OrganizationRole.MEMBER);
        UUID otherMembership = addMember(owner, organizationId, otherSeller, OrganizationRole.MEMBER);
        sellerCard = companyCard(sellerMembership);
        otherCard = companyCard(otherMembership);
    }

    @Test
    void ranksCardsAndCollaboratorsByActivity() throws Exception {
        for (int i = 0; i < 3; i++) {
            view(sellerCard, randomIp(), "SN");
        }
        String ip = randomIp();
        view(otherCard, ip, null);
        event(otherCard, "WHATSAPP_CLICK", ip);

        mockMvc.perform(get("/api/v1/organizations/{id}/analytics", organizationId).with(as(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.views").value(4))
                .andExpect(jsonPath("$.totals.whatsappClicks").value(1))
                .andExpect(jsonPath("$.cards", hasSize(2)))
                .andExpect(jsonPath("$.cards[0].cardId").value(sellerCard.get("id").asText()))
                .andExpect(jsonPath("$.cards[0].label").value("Carte vendeur"))
                .andExpect(jsonPath("$.collaborators", hasSize(2)))
                .andExpect(jsonPath("$.collaborators[0].userId").value(seller.id().toString()))
                .andExpect(jsonPath("$.collaborators[0].totals.views").value(3))
                .andExpect(jsonPath("$.collaborators[1].totals.whatsappClicks").value(1));
    }

    @Test
    void organizationAnalyticsAreReservedToManagement() throws Exception {
        mockMvc.perform(get("/api/v1/organizations/{id}/analytics", organizationId).with(as(owner)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/organizations/{id}/analytics", organizationId).with(as(seller)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
        mockMvc.perform(get("/api/v1/organizations/{id}/analytics", organizationId).with(as(createActiveUser())))
                .andExpect(status().isNotFound());
    }

    @Test
    void holdersSeeTheStatisticsOfTheirOwnCardOnly() throws Exception {
        view(sellerCard, randomIp(), null);

        mockMvc.perform(get("/api/v1/cards/{id}/analytics", sellerCard.get("id").asText()).with(as(seller)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.views").value(1));
        mockMvc.perform(get("/api/v1/cards/{id}/analytics", otherCard.get("id").asText()).with(as(seller)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cards/{id}/analytics", otherCard.get("id").asText()).with(as(manager)))
                .andExpect(status().isOk());
    }

    private JsonNode companyCard(UUID holderMembership) throws Exception {
        String profileId = readJson(mockMvc.perform(post("/api/v1/organizations/{id}/profiles", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("firstName", "A", "lastName", "B"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        JsonNode card = readJson(mockMvc.perform(post("/api/v1/organizations/{id}/cards", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", profileId, "label", "Carte vendeur",
                                "holderMembershipId", holderMembership.toString()))))
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
        return card;
    }
}
