package com.kayconnect.memberships;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class UnitApiIT extends ApiIntegrationTest {

    private UserSummary owner;
    private UUID organizationId;

    @BeforeEach
    void createOrganization() throws Exception {
        owner = createActiveUser();
        organizationId = createOrganization(owner);
    }

    @Test
    void organizesDepartmentsAndTeams() throws Exception {
        String sales = createUnit(owner, "DEPARTMENT", "Ventes", null);
        String retail = createUnit(owner, "TEAM", "Grands comptes", sales);
        String events = createUnit(owner, "TEAM", "Salons", null);

        mockMvc.perform(get("/api/v1/organizations/{id}/units", organizationId).with(as(owner)))
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[?(@.id == '" + retail + "')].parentId").value(sales));

        unitRequest(owner, "TEAM", "Sous-équipe", retail)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNIT_TYPE_MISMATCH"));
        unitRequest(owner, "DEPARTMENT", "Marketing", sales)
                .andExpect(jsonPath("$.code").value("UNIT_PARENT_NOT_ALLOWED"));
        unitRequest(owner, "DEPARTMENT", "VENTES", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("UNIT_NAME_ALREADY_USED"));
        unitRequest(owner, null, "Sans type", null).andExpect(jsonPath("$.code").value("UNIT_TYPE_REQUIRED"));

        mockMvc.perform(put("/api/v1/organizations/{id}/units/{unit}", organizationId, events).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Événements", "parentId", sales))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Événements"))
                .andExpect(jsonPath("$.parentId").value(sales));
    }

    @Test
    void assignsMembersToOneDepartmentAndSeveralTeams() throws Exception {
        String sales = createUnit(owner, "DEPARTMENT", "Ventes", null);
        String marketing = createUnit(owner, "DEPARTMENT", "Marketing", null);
        String retail = createUnit(owner, "TEAM", "Grands comptes", sales);
        String events = createUnit(owner, "TEAM", "Salons", null);
        UserSummary member = createActiveUser();
        UUID membershipId = addMember(owner, organizationId, member, OrganizationRole.MEMBER);

        assign(owner, membershipId, sales, List.of(retail, events))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).param("unitId", events).with(as(owner)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].department.name").value("Ventes"))
                .andExpect(jsonPath("$.content[0].teams", hasSize(2)));

        assign(owner, membershipId, marketing, List.of()).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).param("unitId", events).with(as(owner)))
                .andExpect(jsonPath("$.content", hasSize(0)));
        assign(owner, membershipId, retail, List.of())
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNIT_TYPE_MISMATCH"));
        assign(owner, membershipId, null, List.of(sales))
                .andExpect(jsonPath("$.code").value("UNIT_TYPE_MISMATCH"));
    }

    @Test
    void deletionRules() throws Exception {
        String sales = createUnit(owner, "DEPARTMENT", "Ventes", null);
        String retail = createUnit(owner, "TEAM", "Grands comptes", sales);
        UUID membershipId = addMember(owner, organizationId, createActiveUser(), OrganizationRole.MEMBER);
        assign(owner, membershipId, null, List.of(retail));

        mockMvc.perform(delete("/api/v1/organizations/{id}/units/{unit}", organizationId, sales).with(as(owner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("UNIT_NOT_EMPTY"));
        mockMvc.perform(delete("/api/v1/organizations/{id}/units/{unit}", organizationId, retail).with(as(owner)))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/organizations/{id}/units/{unit}", organizationId, sales).with(as(owner)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).with(as(owner)))
                .andExpect(jsonPath("$.content[1].teams", hasSize(0)));
    }

    @Test
    void managersOrganizeTeamsButMembersCannot() throws Exception {
        UserSummary manager = createActiveUser();
        UserSummary member = createActiveUser();
        addMember(owner, organizationId, manager, OrganizationRole.MANAGER);
        addMember(owner, organizationId, member, OrganizationRole.MEMBER);

        unitRequest(manager, "TEAM", "Terrain", null).andExpect(status().isCreated());
        unitRequest(member, "TEAM", "Interdit", null).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/organizations/{id}/units", organizationId).with(as(member)))
                .andExpect(status().isOk());
    }

    @Test
    void unitsAreIsolatedBetweenOrganizations() throws Exception {
        UserSummary otherOwner = createActiveUser();
        UUID otherOrganization = createOrganization(otherOwner);
        String foreignTeam = readJson(mockMvc.perform(post("/api/v1/organizations/{id}/units", otherOrganization)
                        .with(as(otherOwner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "TEAM", "name", "Étrangère"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        UUID membershipId = addMember(owner, organizationId, createActiveUser(), OrganizationRole.MEMBER);

        assign(owner, membershipId, null, List.of(foreignTeam))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("UNIT_NOT_FOUND"));
        mockMvc.perform(delete("/api/v1/organizations/{id}/units/{unit}", organizationId, foreignTeam).with(as(owner)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/organizations/{id}/units", otherOrganization).with(as(owner)))
                .andExpect(status().isNotFound());
    }

    private String createUnit(UserSummary actor, String type, String name, String parentId) throws Exception {
        return readJson(unitRequest(actor, type, name, parentId)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
    }

    private ResultActions unitRequest(UserSummary actor, String type, String name, String parentId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("type", type);
        body.put("name", name);
        body.put("parentId", parentId);
        return mockMvc.perform(post("/api/v1/organizations/{id}/units", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions assign(UserSummary actor, UUID membershipId, String departmentId, List<String> teamIds)
            throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("departmentId", departmentId);
        body.put("teamIds", teamIds);
        return mockMvc.perform(put("/api/v1/organizations/{id}/members/{m}/units", organizationId, membershipId)
                .with(as(actor)).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }
}
