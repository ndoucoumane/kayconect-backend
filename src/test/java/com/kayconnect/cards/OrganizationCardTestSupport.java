package com.kayconnect.cards;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Organisation avec un propriétaire, une administratrice et un collaborateur (rôle MEMBER).
 */
abstract class OrganizationCardTestSupport extends ApiIntegrationTest {

    protected UserSummary owner;
    protected UserSummary admin;
    protected UserSummary employee;
    protected UUID organizationId;
    protected UUID employeeMembershipId;

    @BeforeEach
    void createOrganization() throws Exception {
        owner = createActiveUser();
        admin = createActiveUser();
        employee = createActiveUser();
        organizationId = createOrganization(owner);
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        employeeMembershipId = addMember(owner, organizationId, employee, OrganizationRole.MEMBER);
    }

    protected String organizationProfile(UserSummary actor) throws Exception {
        return readJson(mockMvc.perform(post("/api/v1/organizations/{id}/profiles", organizationId).with(as(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Moussa", "lastName", "Sow", "jobTitle", "Commercial",
                                "companyName", "Keblink Digital"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
    }

    protected ResultActions organizationCardRequest(UserSummary actor, String profileId, Map<String, ?> extra)
            throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("profileId", profileId, "label", "Carte salarié"));
        body.putAll(extra);
        return mockMvc.perform(post("/api/v1/organizations/{id}/cards", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected JsonNode organizationCard(UserSummary actor, Map<String, ?> extra) throws Exception {
        return readJson(organizationCardRequest(actor, organizationProfile(actor), extra)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    protected JsonNode publishedCardHeldByEmployee() throws Exception {
        JsonNode card = organizationCard(admin, Map.of("holderMembershipId", employeeMembershipId.toString()));
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(admin)))
                .andExpect(status().isOk());
        return card;
    }
}
