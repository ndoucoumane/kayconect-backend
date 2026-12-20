package com.kayconnect.administration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.physicalcards.PhysicalCardTestSupport;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Administration globale : comptes, organisations, modération des cartes, abonnements, statistiques.
 */
class PlatformAdministrationIT extends PhysicalCardTestSupport {

    @Test
    void accountsAreSuspendedReactivatedAndDeactivatedWithSessionsRevoked() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary user = registerVerified();
        JsonNode tokens = login(user.email(), PASSWORD);

        mockMvc.perform(get("/api/v1/platform/users").param("query", user.email().substring(0, 20).toUpperCase())
                        .with(as(admin)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(user.id().toString()));
        mockMvc.perform(get("/api/v1/users/me").with(as(admin))).andExpect(jsonPath("$.platformRole").value("SUPER_ADMIN"));
        mockMvc.perform(get("/api/v1/users/me").with(as(user))).andExpect(jsonPath("$.platformRole").value("NONE"));
        mockMvc.perform(get("/api/v1/platform/users").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(greaterThanOrEqualTo(2)));
        mockMvc.perform(get("/api/v1/platform/users").param("status", "ACTIVE").with(as(admin)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/platform/users/{id}/suspend", user.id()).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
        mockMvc.perform(get("/api/v1/users/me").with(bearer(tokens))).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", user.email(), "password", PASSWORD))))
                .andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
        mockMvc.perform(post("/api/v1/platform/users/{id}/suspend", user.id()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("USER_STATUS_INVALID"));

        mockMvc.perform(post("/api/v1/platform/users/{id}/reactivate", user.id()).with(as(admin)))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        login(user.email(), PASSWORD);
        mockMvc.perform(post("/api/v1/platform/users/{id}/deactivate", user.id()).with(as(admin)))
                .andExpect(jsonPath("$.status").value("DEACTIVATED"));

        mockMvc.perform(post("/api/v1/platform/users/{id}/suspend", user.id()).with(as(user)))
                .andExpect(status().isForbidden());
    }

    @Test
    void platformRolesAreGrantedButNeverSelfAdministered() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary colleague = createActiveUser();
        mockMvc.perform(put("/api/v1/platform/users/{id}/platform-role", colleague.id()).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("platformRole", "SUPER_ADMIN"))))
                .andExpect(jsonPath("$.platformRole").value("SUPER_ADMIN"));
        mockMvc.perform(get("/api/v1/platform/statistics").with(as(colleague))).andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/platform/users/{id}/platform-role", admin.id()).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("platformRole", "NONE"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SELF_ADMINISTRATION_FORBIDDEN"));
        mockMvc.perform(put("/api/v1/platform/users/{id}/platform-role", colleague.id()).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("platformRole", "NONE"))))
                .andExpect(jsonPath("$.platformRole").value("NONE"));
        mockMvc.perform(get("/api/v1/platform/statistics").with(as(colleague))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/platform/audit-events").param("action", "PLATFORM_ROLE_CHANGED")
                        .param("targetId", colleague.id().toString()).with(as(admin)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void aSuspendedOrganizationIsReadOnlyAndItsCardsUnpublished() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        JsonNode card = organizationCard(owner, organizationId);
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/public/cards/{publicId}", card.get("publicId").asText())).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/platform/organizations/{id}/suspend", organizationId).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", "Impayés"))))
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.usedSeats").value(1));
        mockMvc.perform(get("/api/v1/public/cards/{publicId}", card.get("publicId").asText()))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/organizations/{id}", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("name", "Nouveau nom"))))
                .andExpect(jsonPath("$.code").value("ORGANIZATION_NOT_ACTIVE"));
        mockMvc.perform(get("/api/v1/platform/organizations").param("status", "SUSPENDED")
                        .param("query", organizationId.toString().substring(0, 4)).with(as(admin)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/platform/organizations").param("status", "SUSPENDED").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == '%s')]", organizationId.toString()).exists());

        mockMvc.perform(post("/api/v1/platform/organizations/{id}/reactivate", organizationId).with(as(admin)))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/v1/public/cards/{publicId}", card.get("publicId").asText())).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/platform/organizations/{id}/reactivate", organizationId).with(as(admin)))
                .andExpect(jsonPath("$.code").value("ORGANIZATION_STATUS_INVALID"));
    }

    @Test
    void aCardSuspendedForAbuseCanOnlyBeReactivatedByThePlatform() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary owner = createActiveUser();
        JsonNode card = personalCard(owner);
        String publicId = card.get("publicId").asText();

        mockMvc.perform(get("/api/v1/platform/cards").param("query", publicId).with(as(admin)))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(post("/api/v1/platform/cards/{id}/suspend", card.get("id").asText()).with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", "Contenu frauduleux"))))
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.platformSuspendedAt").exists());
        mockMvc.perform(get("/api/v1/public/cards/{publicId}", publicId)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/cards/{id}/reactivate", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CARD_SUSPENDED_BY_PLATFORM"));

        mockMvc.perform(post("/api/v1/platform/cards/{id}/reactivate", card.get("id").asText()).with(as(admin)))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/v1/public/cards/{publicId}", publicId)).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/platform/cards/{id}/reactivate", card.get("id").asText()).with(as(admin)))
                .andExpect(jsonPath("$.code").value("CARD_NOT_SUSPENDED_BY_PLATFORM"));
        mockMvc.perform(get("/api/v1/platform/audit-events").param("targetType", "CARD")
                        .param("targetId", card.get("id").asText()).with(as(admin)))
                .andExpect(jsonPath("$.content[0].action").value("PLATFORM_CARD_REACTIVATED"))
                .andExpect(jsonPath("$.content[1].action").value("PLATFORM_CARD_SUSPENDED"));
    }

    @Test
    void subscriptionsAndGlobalStatisticsAreVisibleToThePlatform() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary subscriber = createProUser();
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        addMember(owner, organizationId, createActiveUser(), OrganizationRole.MEMBER);

        JsonNode pro = ok(mockMvc.perform(get("/api/v1/platform/subscriptions").param("planCode", "PRO")
                .param("status", "ACTIVE").param("size", "200").with(as(admin))));
        assertThat(pro.get("content").findValuesAsText("userId")).contains(subscriber.id().toString());
        mockMvc.perform(get("/api/v1/platform/subscriptions").param("planCode", "UNKNOWN").with(as(admin)))
                .andExpect(status().isNotFound());

        JsonNode statistics = ok(mockMvc.perform(get("/api/v1/platform/statistics").with(as(admin))));
        assertThat(statistics.at("/usersByStatus/ACTIVE").asLong()).isPositive();
        assertThat(statistics.at("/activePaidSubscriptionsByPlan/PRO").asLong()).isPositive();
        assertThat(statistics.at("/activePaidSubscriptionsByPlan/BUSINESS").asLong()).isPositive();
        assertThat(statistics.get("revenueByMonth")).hasSize(12);
        assertThat(statistics.at("/revenueByMonth/11/amount").asLong()).as("mois courant").isPositive();
        assertThat(statistics.get("activeSuperAdmins").asLong()).isPositive();
        mockMvc.perform(get("/api/v1/platform/statistics").with(as(subscriber))).andExpect(status().isForbidden());
    }
}
