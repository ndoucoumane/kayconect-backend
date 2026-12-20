package com.kayconnect.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class EnterpriseQuoteIT extends SubscriptionTestSupport {

    @Test
    void enterpriseIsSoldOnQuoteWithNegotiatedLimits() throws Exception {
        UserSummary owner = createActiveUser();
        UserSummary member = createActiveUser();
        UUID organizationId = createFreeOrganization(owner);
        addMember(owner, organizationId, member, OrganizationRole.MEMBER);
        checkoutRequest(owner, organizationId, "ENTERPRISE", "YEARLY", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PLAN_ON_QUOTE"));

        UserSummary admin = superAdmin();
        quote(member, organizationId, quoteBody(owner, "ENTERPRISE", 40)).andExpect(status().isForbidden());
        quote(admin, organizationId, quoteBody(member, "ENTERPRISE", 40))
                .andExpect(jsonPath("$.code").value("QUOTE_CONTACT_NOT_OWNER"));
        quote(admin, organizationId, quoteBody(owner, "BUSINESS", 40))
                .andExpect(jsonPath("$.code").value("PLAN_NOT_QUOTABLE"));
        quote(admin, organizationId, quoteBody(owner, "ENTERPRISE", 1))
                .andExpect(jsonPath("$.code").value("SEATS_BELOW_USAGE"));

        JsonNode payment = readJson(quote(admin, organizationId, quoteBody(owner, "ENTERPRISE", 40))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.planCode").value("ENTERPRISE"))
                .andExpect(jsonPath("$.amount").value(1500000))
                .andExpect(jsonPath("$.kind").value("NEW"))
                .andExpect(jsonPath("$.negotiatedLimits.maxSeats").value(40))
                .andExpect(jsonPath("$.requestedBy").value(owner.id().toString()))
                .andReturn().getResponse().getContentAsString());
        assertThat(mailer.lastSentTo(owner.email()).orElseThrow().text()).contains("1 500 000 XOF");
        mockMvc.perform(get(base(organizationId)).with(as(owner)))
                .andExpect(jsonPath("$.pendingPayment.reference").value(payment.get("reference").asText()));

        confirm(payment);
        mockMvc.perform(get(base(organizationId)).with(as(owner)))
                .andExpect(jsonPath("$.plan.code").value("ENTERPRISE"))
                .andExpect(jsonPath("$.billingPeriod").value("YEARLY"))
                .andExpect(jsonPath("$.limits.maxSeats").value(40))
                .andExpect(jsonPath("$.limits.maxProfiles").value(30))
                .andExpect(jsonPath("$.limits.maxCards").value(60))
                .andExpect(jsonPath("$.limits.premiumTemplates").value(true));

        quote(admin, organizationId, quoteBody(owner, "ENTERPRISE", 40))
                .andExpect(jsonPath("$.kind").value("RENEWAL"));
        quote(admin, organizationId, quoteBody(owner, "ENTERPRISE", 60))
                .andExpect(jsonPath("$.kind").value("CHANGE"));
        mockMvc.perform(post(base(organizationId) + "/resume").with(as(owner)))
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_NOT_CANCELED"));
    }

    private ResultActions quote(UserSummary actor, UUID organizationId, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/v1/platform/organizations/{id}/quotes", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private static Map<String, Object> quoteBody(UserSummary contact, String planCode, int maxSeats) {
        Map<String, Object> body = new HashMap<>();
        body.put("planCode", planCode);
        body.put("billingPeriod", "YEARLY");
        body.put("price", 1_500_000);
        body.put("maxSeats", maxSeats);
        body.put("maxProfiles", 30);
        body.put("maxCards", 60);
        body.put("contactUserId", contact.id().toString());
        return body;
    }
}
