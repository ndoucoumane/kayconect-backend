package com.kayconect.profiles;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.authorization.OrganizationRole;
import com.kayconect.identity.UserSummary;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class ProfileOrganizationIT extends ProfileApiTestSupport {

    private UserSummary owner;
    private UserSummary admin;
    private UserSummary member;
    private UUID organizationId;

    @BeforeEach
    void createOrganization() throws Exception {
        owner = createActiveUser();
        admin = createActiveUser();
        member = createActiveUser();
        organizationId = createOrganization(owner);
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        addMember(owner, organizationId, member, OrganizationRole.MEMBER);
    }

    @Test
    void memberCreatesAProfileAssociatedWithTheOrganization() throws Exception {
        JsonNode profile = createProfile(member, Map.of("organizationId", organizationId.toString()));

        mockMvc.perform(get("/api/v1/profiles/{id}", profile.get("id").asText()).with(as(member)))
                .andExpect(jsonPath("$.organizationId").value(organizationId.toString()));
    }

    @Test
    void cannotAssociateAProfileWithAnOrganizationWithoutMembership() throws Exception {
        UserSummary outsider = createActiveUser();

        createProfileRequest(outsider, Map.of("firstName", "A", "lastName", "B", "organizationId", organizationId.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORGANIZATION_NOT_FOUND"));

        UUID personal = createProfileId(outsider);
        mockMvc.perform(put("/api/v1/profiles/{id}", personal).with(as(outsider)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "A", "lastName", "B", "organizationId", organizationId.toString()))))
                .andExpect(status().isNotFound());
    }

    @Test
    void ownerAndAdminCanReadAssociatedProfiles() throws Exception {
        JsonNode associated = createProfile(member, Map.of("organizationId", organizationId.toString()));
        createProfile(member, Map.of());

        for (UserSummary reader : new UserSummary[] {owner, admin}) {
            mockMvc.perform(get("/api/v1/organizations/{org}/profiles", organizationId).with(as(reader)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].id").value(associated.get("id").asText()));
            mockMvc.perform(get("/api/v1/organizations/{org}/profiles/{id}", organizationId, associated.get("id").asText())
                            .with(as(reader)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName").value("Awa"));
        }
    }

    @Test
    void regularMembersCannotReadOrganizationProfiles() throws Exception {
        mockMvc.perform(get("/api/v1/organizations/{org}/profiles", organizationId).with(as(member)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
    }

    @Test
    void personalProfilesAndOtherOrganizationsProfilesAreNotExposed() throws Exception {
        JsonNode personal = createProfile(member, Map.of());
        UserSummary otherOwner = createActiveUser();
        UUID otherOrganization = createOrganization(otherOwner);
        JsonNode foreign = createProfile(otherOwner, Map.of("organizationId", otherOrganization.toString()));

        mockMvc.perform(get("/api/v1/organizations/{org}/profiles/{id}", organizationId, personal.get("id").asText())
                        .with(as(owner)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/organizations/{org}/profiles/{id}", organizationId, foreign.get("id").asText())
                        .with(as(owner)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/organizations/{org}/profiles", otherOrganization).with(as(owner)))
                .andExpect(status().isNotFound());
    }
}
