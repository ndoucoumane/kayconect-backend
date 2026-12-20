package com.kayconnect.cards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

class OrganizationCardIT extends OrganizationCardTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void organizationProfilesAndCardsBelongToTheOrganization() throws Exception {
        String profileId = organizationProfile(admin);
        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(admin)))
                .andExpect(jsonPath("$.organizationOwned").value(true))
                .andExpect(jsonPath("$.organizationId").value(organizationId.toString()));
        mockMvc.perform(get("/api/v1/profiles").with(as(admin))).andExpect(jsonPath("$.totalElements").value(0));

        JsonNode card = readJson(organizationCardRequest(admin, profileId,
                        Map.of("holderMembershipId", employeeMembershipId.toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.organizationId").value(organizationId.toString()))
                .andExpect(jsonPath("$.holderUserId").value(employee.id().toString()))
                .andExpect(jsonPath("$.primary").value(false))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(get("/api/v1/cards").with(as(admin))).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/organizations/{id}/cards", organizationId).with(as(owner)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(card.get("id").asText()));
    }

    @Test
    void administratorsUseTheCommonCardEndpoints() throws Exception {
        JsonNode card = organizationCard(admin, Map.of());
        String id = card.get("id").asText();
        String alias = "keblink-" + UUID.randomUUID().toString().substring(0, 6);

        mockMvc.perform(post("/api/v1/cards/{id}/publish", id).with(as(owner))).andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/cards/{id}/alias", id).with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("alias", alias))))
                .andExpect(jsonPath("$.alias").value(alias));
        mockMvc.perform(get("/api/v1/cards/{id}/qr-code.png", id).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"));
        mockMvc.perform(get("/api/v1/cards/{id}/scan-stats", id).with(as(owner))).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/cards/{id}/duplicate", id).with(as(admin)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.organizationId").value(organizationId.toString()))
                .andExpect(jsonPath("$.holderUserId").doesNotExist());
        mockMvc.perform(post("/api/v1/cards/{id}/make-primary", id).with(as(admin)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ORGANIZATION_CARD_NOT_PRIMARY"));
    }

    @Test
    void collaboratorsWithoutPermissionCannotManageCompanyCards() throws Exception {
        JsonNode card = publishedCardHeldByEmployee();
        String id = card.get("id").asText();
        UserSummary outsider = createActiveUser();

        for (UserSummary user : new UserSummary[] {employee, outsider}) {
            int expected = user == employee ? 403 : 404;
            mockMvc.perform(post("/api/v1/cards/{id}/suspend", id).with(as(user)))
                    .andExpect(status().is(expected));
            mockMvc.perform(get("/api/v1/cards/{id}/qr-code", id).with(as(user)))
                    .andExpect(status().is(expected));
            mockMvc.perform(get("/api/v1/organizations/{id}/cards", organizationId).with(as(user)))
                    .andExpect(status().is(expected));
        }
        organizationCardRequest(employee, organizationProfile(admin), Map.of()).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/organizations/{id}/profiles", organizationId).with(as(employee))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "X", "lastName", "Y"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cards/{id}", id).with(as(admin))).andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void holderSeesAssignedCards() throws Exception {
        JsonNode card = publishedCardHeldByEmployee();

        mockMvc.perform(get("/api/v1/cards/assigned").with(as(employee)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(card.get("id").asText()));
        mockMvc.perform(get("/api/v1/cards/assigned").with(as(admin))).andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void cardIsReassignedWithoutChangingItsUrl() throws Exception {
        JsonNode card = publishedCardHeldByEmployee();
        UserSummary newcomer = createActiveUser();
        UUID newcomerMembershipId = addMember(owner, organizationId, newcomer, OrganizationRole.MEMBER);

        mockMvc.perform(put("/api/v1/organizations/{org}/cards/{id}/holder", organizationId, card.get("id").asText())
                        .with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("membershipId", newcomerMembershipId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holderUserId").value(newcomer.id().toString()))
                .andExpect(jsonPath("$.publicId").value(card.get("publicId").asText()));
        mockMvc.perform(delete("/api/v1/organizations/{org}/cards/{id}/holder", organizationId, card.get("id").asText())
                        .with(as(admin)))
                .andExpect(jsonPath("$.holderUserId").doesNotExist());

        UserSummary outsider = createActiveUser();
        UUID foreignMembership = addMember(outsider, createOrganization(outsider), createActiveUser(), OrganizationRole.MEMBER);
        mockMvc.perform(put("/api/v1/organizations/{org}/cards/{id}/holder", organizationId, card.get("id").asText())
                        .with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("membershipId", foreignMembership.toString()))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBERSHIP_NOT_FOUND"));
    }

    @Test
    void companyCardsOnlyUseCompanyProfilesOfTheSameOrganization() throws Exception {
        String personalProfile = readJson(mockMvc.perform(post("/api/v1/profiles").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Perso", "lastName", "Admin"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        UserSummary otherOwner = createActiveUser();
        UUID otherOrganization = createOrganization(otherOwner);
        String foreignProfile = readJson(mockMvc.perform(post("/api/v1/organizations/{id}/profiles", otherOrganization)
                        .with(as(otherOwner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "A", "lastName", "B"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        organizationCardRequest(admin, personalProfile, Map.of())
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
        organizationCardRequest(admin, foreignProfile, Map.of()).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/cards").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", organizationProfile(admin), "label", "Perso"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/profiles/{id}", organizationProfile(admin)).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "A", "lastName", "B"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ORGANIZATION_PROFILE_LOCKED"));
    }

    @Test
    void companyCardDisappearsWhenTheOrganizationIsSuspended() throws Exception {
        JsonNode card = publishedCardHeldByEmployee();
        mockMvc.perform(get("/api/v1/public/cards/{id}", card.get("publicId").asText())).andExpect(status().isOk());

        jdbcTemplate.update("update organizations set status = 'SUSPENDED' where id = ?", organizationId);

        mockMvc.perform(get("/api/v1/public/cards/{id}", card.get("publicId").asText())).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("select status from digital_cards where id = ?::uuid", String.class,
                card.get("id").asText())).isEqualTo("ACTIVE");
    }
}
