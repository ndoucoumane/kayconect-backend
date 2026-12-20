package com.kayconnect.subscriptions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

abstract class SubscriptionTestSupport extends ApiIntegrationTest {

    protected UserSummary superAdmin() {
        return userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);
    }

    /** Racine des endpoints d'abonnement : personnel ({@code organizationId} nul) ou d'organisation. */
    protected static String base(UUID organizationId) {
        return organizationId == null
                ? "/api/v1/subscriptions/me"
                : "/api/v1/organizations/" + organizationId + "/subscription";
    }

    protected ResultActions checkoutRequest(UserSummary actor, UUID organizationId, String planCode, String period,
            Integer seats) throws Exception {
        return checkoutRequest(actor, organizationId, planCode, period, seats, null);
    }

    protected ResultActions checkoutRequest(UserSummary actor, UUID organizationId, String planCode, String period,
            Integer seats, String paymentProvider) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("planCode", planCode, "billingPeriod", period));
        if (seats != null) {
            body.put("seats", seats);
        }
        if (paymentProvider != null) {
            body.put("paymentProvider", paymentProvider);
        }
        return mockMvc.perform(post(base(organizationId) + "/checkout").with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected JsonNode checkout(UserSummary actor, UUID organizationId, String planCode, String period, Integer seats)
            throws Exception {
        return readJson(checkoutRequest(actor, organizationId, planCode, period, seats)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    protected ResultActions trialRequest(UserSummary actor, UUID organizationId, String planCode, Integer seats)
            throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("planCode", planCode));
        if (seats != null) {
            body.put("seats", seats);
        }
        return mockMvc.perform(post(base(organizationId) + "/trial").with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected ResultActions confirmRequest(UserSummary admin, JsonNode payment) throws Exception {
        return mockMvc.perform(post("/api/v1/platform/payments/{id}/confirm", payment.get("id").asText()).with(as(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("providerReference", "WAVE-T123"))));
    }

    protected JsonNode confirm(JsonNode payment) throws Exception {
        return readJson(confirmRequest(superAdmin(), payment)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    protected JsonNode overview(UserSummary actor, UUID organizationId) throws Exception {
        return readJson(mockMvc.perform(get(base(organizationId)).with(as(actor)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    protected ResultActions createProfileRequest(UserSummary owner) throws Exception {
        return mockMvc.perform(post("/api/v1/profiles").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("firstName", "Awa", "lastName", "Diop"))));
    }

    protected ResultActions createCardRequest(UserSummary owner, String profileId) throws Exception {
        return mockMvc.perform(post("/api/v1/cards").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("profileId", profileId, "label", "Carte salon"))));
    }

    protected ResultActions createOrganizationProfileRequest(UserSummary actor, UUID organizationId) throws Exception {
        return mockMvc.perform(post("/api/v1/organizations/{id}/profiles", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("firstName", "Moussa", "lastName", "Sow"))));
    }

    protected ResultActions createOrganizationCardRequest(UserSummary actor, UUID organizationId, String profileId)
            throws Exception {
        return mockMvc.perform(post("/api/v1/organizations/{id}/cards", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("profileId", profileId, "label", "Carte salarié"))));
    }

    protected String idOf(ResultActions created) throws Exception {
        return readJson(created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .get("id").asText();
    }
}
