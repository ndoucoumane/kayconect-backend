package com.kayconnect.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.memberships.MembershipService;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * Isolation stricte entre deux organisations : l'owner de A ne peut ni lire, ni modifier, ni
 * même détecter les données de B, y compris en substituant des identifiants dans les URL.
 */
class TenantIsolationIT extends ApiIntegrationTest {

    @Autowired
    private MembershipService membershipService;

    private UserSummary alice;
    private UserSummary bob;
    private UserSummary bobMember;
    private UUID organizationA;
    private UUID organizationB;
    private UUID bobMemberMembershipId;

    @BeforeEach
    void createTwoTenants() throws Exception {
        alice = createActiveUser();
        bob = createActiveUser();
        bobMember = createActiveUser();
        organizationA = createOrganization(alice);
        organizationB = createOrganization(bob);
        bobMemberMembershipId = addMember(bob, organizationB, bobMember, OrganizationRole.MEMBER);
    }

    @Test
    void foreignOrganizationIsInvisible() throws Exception {
        mockMvc.perform(get("/api/v1/organizations/{id}", organizationB).with(as(alice)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORGANIZATION_NOT_FOUND"));
        mockMvc.perform(put("/api/v1/organizations/{id}", organizationB).with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Piratée"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/organizations/{id}", organizationB).with(as(bob)))
                .andExpect(jsonPath("$.name").value(org.hamcrest.Matchers.not("Piratée")));
    }

    @Test
    void foreignAndNonexistentOrganizationsAreIndistinguishable() throws Exception {
        String foreign = mockMvc.perform(get("/api/v1/organizations/{id}", organizationB).with(as(alice)))
                .andReturn().getResponse().getContentAsString();
        UUID missing = UUID.randomUUID();
        String nonexistent = mockMvc.perform(get("/api/v1/organizations/{id}", missing).with(as(alice)))
                .andReturn().getResponse().getContentAsString();

        JsonNode foreignBody = readJson(foreign);
        JsonNode nonexistentBody = readJson(nonexistent);
        assertThat(foreignBody.get("code")).isEqualTo(nonexistentBody.get("code"));
        assertThat(foreignBody.get("detail")).isEqualTo(nonexistentBody.get("detail"));
        assertThat(foreignBody.get("status")).isEqualTo(nonexistentBody.get("status"));
    }

    @Test
    void foreignMembersCannotBeListedOrManaged() throws Exception {
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationB).with(as(alice)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/organizations/{id}/invitations", organizationB).with(as(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", alice.email(), "role", "ORGANIZATION_OWNER"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/organizations/{id}/members/{m}", organizationB, bobMemberMembershipId)
                        .with(as(alice)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("role", "VIEWER"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationB, bobMemberMembershipId)
                        .with(as(alice)))
                .andExpect(status().isNotFound());

        assertThat(membershipService.findActiveRole(organizationB, alice.id())).isEmpty();
        assertThat(membershipService.findActiveRole(organizationB, bobMember.id())).contains(OrganizationRole.MEMBER);
    }

    @Test
    void membershipIdentifierFromAnotherOrganizationCannotBeSubstituted() throws Exception {
        mockMvc.perform(patch("/api/v1/organizations/{id}/members/{m}", organizationA, bobMemberMembershipId)
                        .with(as(alice)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("role", "VIEWER"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBERSHIP_NOT_FOUND"));
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationA, bobMemberMembershipId)
                        .with(as(alice)))
                .andExpect(status().isNotFound());

        assertThat(membershipService.findActiveRole(organizationB, bobMember.id())).contains(OrganizationRole.MEMBER);
    }

    @Test
    void organizationListIsScopedToTheCurrentUser() throws Exception {
        mockMvc.perform(get("/api/v1/organizations").with(as(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(organizationA.toString()));
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationA).with(as(alice)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].userId").value(alice.id().toString()));
    }

    @Test
    void superAdminHasNoImplicitAccessThroughOrganizationEndpoints() throws Exception {
        UserSummary superAdmin = userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);

        mockMvc.perform(get("/api/v1/organizations/{id}", organizationB).with(as(superAdmin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationB).with(as(superAdmin)))
                .andExpect(status().isNotFound());
    }
}
