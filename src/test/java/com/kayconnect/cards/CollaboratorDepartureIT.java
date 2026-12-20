package com.kayconnect.cards;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Départ d'un collaborateur : ses cartes d'entreprise sont suspendues et retirées de son nom, ses
 * profils personnels se détachent de l'organisation ; la carte peut être réattribuée sur la même URL.
 */
class CollaboratorDepartureIT extends OrganizationCardTestSupport {

    @Test
    void leavingSuspendsAndReleasesCompanyCards() throws Exception {
        JsonNode card = publishedCardHeldByEmployee();

        mockMvc.perform(post("/api/v1/organizations/{id}/members/me/leave", organizationId).with(as(employee)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/cards/{id}", card.get("id").asText()).with(as(admin)))
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.holderUserId").doesNotExist());
        mockMvc.perform(get("/api/v1/public/cards/{id}", card.get("publicId").asText())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/cards/assigned").with(as(employee))).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void removalByAnAdministratorHasTheSameEffect() throws Exception {
        JsonNode card = publishedCardHeldByEmployee();

        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationId, employeeMembershipId).with(as(admin)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/cards/{id}", card.get("id").asText()).with(as(admin)))
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.holderUserId").doesNotExist());
    }

    @Test
    void cardIsReassignedAndReactivatedOnTheSameUrl() throws Exception {
        JsonNode card = publishedCardHeldByEmployee();
        mockMvc.perform(post("/api/v1/organizations/{id}/members/me/leave", organizationId).with(as(employee)));
        UserSummary successor = createActiveUser();
        UUID successorMembership = addMember(owner, organizationId, successor, OrganizationRole.MEMBER);

        mockMvc.perform(put("/api/v1/organizations/{org}/cards/{id}/holder", organizationId, card.get("id").asText())
                        .with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("membershipId", successorMembership.toString()))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/cards/{id}/reactivate", card.get("id").asText()).with(as(admin)))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.publicId").value(card.get("publicId").asText()));
        mockMvc.perform(get("/api/v1/public/cards/{id}", card.get("publicId").asText())).andExpect(status().isOk());
    }

    @Test
    void personalProfilesAreDetachedFromTheOrganization() throws Exception {
        String personalProfile = readJson(mockMvc.perform(post("/api/v1/profiles").with(as(employee))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Moussa", "lastName", "Sow", "organizationId", organizationId.toString()))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(get("/api/v1/organizations/{id}/profiles/{p}", organizationId, personalProfile).with(as(admin)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/organizations/{id}/members/me/leave", organizationId).with(as(employee)));

        mockMvc.perform(get("/api/v1/organizations/{id}/profiles/{p}", organizationId, personalProfile).with(as(admin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/profiles/{id}", personalProfile).with(as(employee)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").doesNotExist());
    }
}
