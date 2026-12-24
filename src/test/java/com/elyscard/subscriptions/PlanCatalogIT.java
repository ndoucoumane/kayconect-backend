package com.elyscard.subscriptions;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.elyscard.identity.UserSummary;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class PlanCatalogIT extends SubscriptionTestSupport {

    @Test
    void availablePlansArePublicAndPricedInXof() throws Exception {
        mockMvc.perform(get("/api/v1/public/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code",
                        hasItems("FREE", "BASIC", "PRO", "ELITE", "ORGANIZATION_FREE", "BUSINESS", "ENTERPRISE")))
                .andExpect(jsonPath("$[?(@.code == 'PRO')].trialDays", contains(14)))
                .andExpect(jsonPath("$[?(@.code == 'ENTERPRISE')].quoteOnly", contains(true)))
                .andExpect(jsonPath("$[?(@.code == 'ENTERPRISE')].monthlyPrice").isEmpty())
                .andExpect(jsonPath("$[?(@.code == 'PRO')].monthlyPrice").isEmpty())
                .andExpect(jsonPath("$[?(@.code == 'BASIC')].yearlyPrice", contains(9900)))
                .andExpect(jsonPath("$[?(@.code == 'PRO')].yearlyPrice", contains(14900)))
                .andExpect(jsonPath("$[?(@.code == 'ELITE')].yearlyPrice", contains(34900)))
                .andExpect(jsonPath("$[?(@.code == 'BASIC')].includedCardProductCode", contains("PVC_NFC")))
                .andExpect(jsonPath("$[?(@.code == 'PRO')].includedCardProductCode", contains("PVC_NFC")))
                .andExpect(jsonPath("$[?(@.code == 'ELITE')].includedCardProductCode", contains("PREMIUM_NFC")))
                .andExpect(jsonPath("$[?(@.code == 'FREE')].includedCardProductCode").isEmpty())
                .andExpect(jsonPath("$[?(@.code == 'PRO')].currency", contains("XOF")))
                .andExpect(jsonPath("$[?(@.code == 'BUSINESS')].perSeat", contains(true)))
                .andExpect(jsonPath("$[?(@.code == 'BUSINESS')].monthlyPrice", contains(2500)))
                .andExpect(jsonPath("$[?(@.code == 'FREE')].maxCards", contains(1)))
                .andExpect(jsonPath("$[0].available").doesNotExist());

        mockMvc.perform(get("/api/v1/public/plans").param("scope", "ORGANIZATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", contains("ORGANIZATION_FREE", "BUSINESS", "ENTERPRISE")));
    }

    @Test
    void administrationUpdatesLimitsAndPricesWithConsistencyChecks() throws Exception {
        UserSummary admin = superAdmin();
        JsonNode original = plan(admin, "PRO");
        try {
            Map<String, Object> settings = settingsOf(original);
            settings.put("monthlyPrice", 3500);
            settings.put("maxCards", 6);
            updatePlan(admin, "PRO", settings)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.monthlyPrice").value(3500))
                    .andExpect(jsonPath("$.maxCards").value(6))
                    .andExpect(jsonPath("$.available").value(true));

            settings.put("yearlyPrice", null);
            updatePlan(admin, "PRO", settings)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("PLAN_INVALID"));

            settings.put("yearlyPrice", 14900);
            settings.put("maxSeats", 10);
            updatePlan(admin, "PRO", settings).andExpect(jsonPath("$.code").value("PLAN_INVALID"));

            settings.put("maxSeats", null);
            settings.put("available", false);
            updatePlan(admin, "PRO", settings).andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/public/plans"))
                    .andExpect(jsonPath("$[*].code", not(hasItems("PRO"))));
            checkoutRequest(createActiveUser(), null, "PRO", "YEARLY", null)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("PLAN_NOT_PURCHASABLE"));
        } finally {
            updatePlan(admin, "PRO", settingsOf(original)).andExpect(status().isOk());
        }

        Map<String, Object> free = settingsOf(plan(admin, "FREE"));
        free.put("monthlyPrice", 1000);
        free.put("yearlyPrice", 10000);
        updatePlan(admin, "FREE", free).andExpect(jsonPath("$.code").value("PLAN_INVALID"));
        Map<String, Object> enterprise = settingsOf(plan(admin, "ENTERPRISE"));
        enterprise.put("trialDays", 14);
        updatePlan(admin, "ENTERPRISE", enterprise).andExpect(jsonPath("$.code").value("PLAN_INVALID"));
        updatePlan(admin, "UNKNOWN", settingsOf(original)).andExpect(status().isNotFound());
    }

    @Test
    void onlyThePlatformAdministrationManagesPlans() throws Exception {
        UserSummary user = createActiveUser();
        mockMvc.perform(get("/api/v1/platform/plans").with(as(user))).andExpect(status().isForbidden());
        updatePlan(user, "PRO", settingsOf(plan(superAdmin(), "PRO"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/platform/payments").with(as(user))).andExpect(status().isForbidden());
    }

    private JsonNode plan(UserSummary admin, String code) throws Exception {
        for (JsonNode plan : readJson(mockMvc.perform(get("/api/v1/platform/plans").with(as(admin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString())) {
            if (plan.get("code").asText().equals(code)) {
                return plan;
            }
        }
        throw new IllegalStateException("Plan not found: " + code);
    }

    private ResultActions updatePlan(UserSummary actor, String code, Map<String, Object> settings) throws Exception {
        return mockMvc.perform(put("/api/v1/platform/plans/{code}", code).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(settings)));
    }

    private static Map<String, Object> settingsOf(JsonNode plan) {
        Map<String, Object> settings = new HashMap<>();
        for (String field : new String[] {"name", "description"}) {
            settings.put(field, plan.hasNonNull(field) ? plan.get(field).asText() : null);
        }
        for (String field : new String[] {"maxProfiles", "maxCards", "maxSeats", "analyticsHistoryDays", "trialDays",
                "monthlyPrice", "yearlyPrice", "displayOrder"}) {
            settings.put(field, plan.hasNonNull(field) ? plan.get(field).asLong() : null);
        }
        settings.put("premiumTemplates", plan.get("premiumTemplates").asBoolean());
        settings.put("available", plan.get("available").asBoolean());
        return settings;
    }
}
