package com.kayconnect.contacts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Contacts d'entreprise : visibles par leur collecteur et par les managers ; ils restent à
 * l'organisation au départ du collaborateur.
 */
class OrganizationContactIT extends ContactTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UserSummary owner;
    private UserSummary manager;
    private UserSummary seller;
    private UserSummary otherSeller;
    private UserSummary viewer;
    private UUID organizationId;

    @BeforeEach
    void createOrganization() throws Exception {
        owner = createActiveUser();
        manager = createActiveUser();
        seller = createActiveUser();
        otherSeller = createActiveUser();
        viewer = createActiveUser();
        organizationId = createOrganization(owner);
        addMember(owner, organizationId, manager, OrganizationRole.MANAGER);
        addMember(owner, organizationId, seller, OrganizationRole.MEMBER);
        addMember(owner, organizationId, otherSeller, OrganizationRole.MEMBER);
        addMember(owner, organizationId, viewer, OrganizationRole.VIEWER);
    }

    @Test
    void collectorsSeeTheirContactsAndManagersSeeAll() throws Exception {
        String contactId = createContact(seller, Map.of("organizationId", organizationId.toString())).get("id").asText();
        createContact(otherSeller, Map.of("organizationId", organizationId.toString()));
        createContact(seller, Map.of());

        orgList(seller).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].collectedBy").value(seller.id().toString()));
        orgList(manager).andExpect(jsonPath("$.totalElements").value(2));
        orgList(owner).andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/v1/contacts/{id}", contactId).with(as(manager))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/contacts/{id}", contactId).with(as(otherSeller))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/contacts").with(as(manager))).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void viewersAndOutsidersCannotCollectOrRead() throws Exception {
        createContactRequest(viewer, Map.of("firstName", "A", "email", "a@b.sn", "organizationId", organizationId.toString()))
                .andExpect(status().isForbidden());
        orgList(viewer).andExpect(status().isForbidden());
        UserSummary outsider = createActiveUser();
        createContactRequest(outsider, Map.of("firstName", "A", "email", "a@b.sn", "organizationId", organizationId.toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/contacts").param("organizationId", organizationId.toString()).with(as(outsider)))
                .andExpect(status().isNotFound());
    }

    @Test
    void contactsStayWithTheOrganizationWhenTheCollectorLeaves() throws Exception {
        String contactId = createContact(seller, Map.of("organizationId", organizationId.toString())).get("id").asText();
        mockMvc.perform(post("/api/v1/contacts/{id}/reminders", contactId).with(as(seller))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Relancer", "dueAt", Instant.now().plusSeconds(60).toString()))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/organizations/{id}/members/me/leave", organizationId).with(as(seller)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/contacts/{id}", contactId).with(as(seller))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/contacts/{id}", contactId).with(as(manager))).andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("select count(*) from contact_reminders where contact_id = ?::uuid",
                Integer.class, contactId)).isZero();
    }

    private org.springframework.test.web.servlet.ResultActions orgList(UserSummary user) throws Exception {
        return mockMvc.perform(get("/api/v1/contacts").param("organizationId", organizationId.toString()).with(as(user)));
    }
}
