package com.kayconect.organizations;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.identity.UserStatus;
import com.kayconect.identity.UserSummary;
import com.kayconect.organizations.domain.Organization;
import com.kayconect.organizations.domain.OrganizationStatus;
import com.kayconect.organizations.infrastructure.OrganizationRepository;
import com.kayconect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class OrganizationApiIT extends ApiIntegrationTest {

    @Autowired
    private OrganizationRepository organizationRepository;

    @Test
    void createsOrganizationWithCreatorAsOwner() throws Exception {
        UserSummary owner = createActiveUser();
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Café Ndiaye & Fils " + UUID.randomUUID().toString().substring(0, 6));
        body.put("legalName", "Café Ndiaye & Fils SARL");
        body.put("registrationNumber", "SN-DKR-2024-B-12345");
        body.put("taxId", "0012345678");
        body.put("email", "Contact@Ndiaye.SN");
        body.put("phone", "+221338001122");
        body.put("website", "https://ndiaye.sn");
        body.put("city", "Dakar");
        body.put("countryCode", "SN");
        body.put("logoUrl", "https://cdn.kayconect.test/logo.png");
        body.put("brandColor", "#0a66c2");

        mockMvc.perform(post("/api/v1/organizations").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.slug").value(matchesPattern("^cafe-ndiaye-fils-[a-z0-9]{6}$")))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.myRole").value("ORGANIZATION_OWNER"))
                .andExpect(jsonPath("$.email").value("contact@ndiaye.sn"))
                .andExpect(jsonPath("$.brandColor").value("#0A66C2"))
                .andExpect(jsonPath("$.settings.defaultLocale").value("fr"))
                .andExpect(jsonPath("$.settings.timezone").value("Africa/Dakar"))
                .andExpect(jsonPath("$.createdAt").value(notNullValue()));
    }

    @Test
    void explicitSlugMustBeUnique() throws Exception {
        UserSummary owner = createActiveUser();
        String slug = "org-" + UUID.randomUUID().toString().substring(0, 8);
        String body = json(Map.of("name", "Première", "slug", slug));

        mockMvc.perform(post("/api/v1/organizations").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(slug));
        mockMvc.perform(post("/api/v1/organizations").with(as(createActiveUser()))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Seconde", "slug", slug))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLUG_ALREADY_USED"));
    }

    @Test
    void generatedSlugIsDisambiguatedWhenTaken() throws Exception {
        String name = uniqueName("Twin");
        String first = readJson(mockMvc.perform(post("/api/v1/organizations").with(as(createActiveUser()))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", name))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("slug").asText();

        mockMvc.perform(post("/api/v1/organizations").with(as(createActiveUser()))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", name))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(matchesPattern("^" + first + "-[a-z0-9]{6}$")));
    }

    @Test
    void rejectsInvalidDataWithProblemDetails() throws Exception {
        Map<String, Object> body = Map.of(
                "name", " ",
                "phone", "77 123 45 67",
                "countryCode", "XX",
                "brandColor", "blue",
                "logoUrl", "http://insecure.test/logo.png",
                "slug", "Not A Slug",
                "settings", Map.of("timezone", "Mars/Olympus"));

        mockMvc.perform(post("/api/v1/organizations").with(as(createActiveUser()))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder(
                        "name", "phone", "countryCode", "brandColor", "logoUrl", "slug", "settings.timezone")));
    }

    @Test
    void malformedJsonIsABadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/organizations").with(as(createActiveUser()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void inactiveAccountCannotCreateOrganization() throws Exception {
        UserSummary pending = createUser(UserStatus.PENDING_VERIFICATION);

        mockMvc.perform(post("/api/v1/organizations").with(as(pending))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Refusée"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVE"));
    }

    @Test
    void anonymousRequestsAreRejected() throws Exception {
        mockMvc.perform(post("/api/v1/organizations")
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Anonyme"))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/organizations")).andExpect(status().isUnauthorized());
    }

    @Test
    void listsOnlyMyOrganizationsWithPagination() throws Exception {
        UserSummary user = createActiveUser();
        UUID first = createOrganization(user);
        UUID second = createOrganization(user);
        UserSummary otherOwner = createActiveUser();
        UUID third = createOrganization(otherOwner);
        addMember(otherOwner, third, user, OrganizationRole.VIEWER);
        createOrganization(otherOwner);

        mockMvc.perform(get("/api/v1/organizations").param("page", "0").param("size", "2").with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(first.toString()))
                .andExpect(jsonPath("$.content[1].id").value(second.toString()))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(get("/api/v1/organizations").param("page", "1").param("size", "2").with(as(user)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(third.toString()))
                .andExpect(jsonPath("$.content[0].myRole").value("VIEWER"));
    }

    @Test
    void pageSizeIsCapped() throws Exception {
        mockMvc.perform(get("/api/v1/organizations").param("size", "10000").with(as(createActiveUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void userCanHaveDifferentRolesInDifferentOrganizations() throws Exception {
        UserSummary user = createActiveUser();
        UserSummary ownerA = createActiveUser();
        UserSummary ownerB = createActiveUser();
        UUID organizationA = createOrganization(ownerA);
        UUID organizationB = createOrganization(ownerB);
        addMember(ownerA, organizationA, user, OrganizationRole.ORGANIZATION_ADMIN);
        addMember(ownerB, organizationB, user, OrganizationRole.MEMBER);

        mockMvc.perform(get("/api/v1/organizations/{id}", organizationA).with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("ORGANIZATION_ADMIN"));
        mockMvc.perform(get("/api/v1/organizations/{id}", organizationB).with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("MEMBER"));
        mockMvc.perform(put("/api/v1/organizations/{id}", organizationA).with(as(user))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Renommée par l'admin"))))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/v1/organizations/{id}", organizationB).with(as(user))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Interdit"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
    }

    @Test
    void ownerUpdatesOrganizationWithFullReplacement() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        String slug = readJson(mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(owner)))
                .andReturn().getResponse().getContentAsString()).get("slug").asText();

        mockMvc.perform(put("/api/v1/organizations/{id}", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "name", "Nouveau nom",
                                "city", "Thiès",
                                "settings", Map.of("defaultLocale", "en", "timezone", "Europe/Paris")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nouveau nom"))
                .andExpect(jsonPath("$.city").value("Thiès"))
                .andExpect(jsonPath("$.slug").value(slug))
                .andExpect(jsonPath("$.settings.defaultLocale").value("en"))
                .andExpect(jsonPath("$.settings.timezone").value("Europe/Paris"));
    }

    @Test
    void viewerAndManagerCannotUpdate() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        for (OrganizationRole role : new OrganizationRole[] {OrganizationRole.VIEWER, OrganizationRole.MANAGER}) {
            UserSummary member = createActiveUser();
            addMember(owner, organizationId, member, role);
            mockMvc.perform(put("/api/v1/organizations/{id}", organizationId).with(as(member))
                            .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Interdit"))))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void suspendedOrganizationCannotBeUpdated() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        Organization organization = organizationRepository.findById(organizationId).orElseThrow();
        organization.changeStatus(OrganizationStatus.SUSPENDED);
        organizationRepository.saveAndFlush(organization);

        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
        mockMvc.perform(put("/api/v1/organizations/{id}", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Modif"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ORGANIZATION_NOT_ACTIVE"));
    }

    @Test
    void invalidIdentifierIsABadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/organizations/{id}", "not-a-uuid").with(as(createActiveUser())))
                .andExpect(status().isBadRequest());
    }
}
