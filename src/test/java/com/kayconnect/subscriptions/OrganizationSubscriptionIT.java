package com.kayconnect.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class OrganizationSubscriptionIT extends SubscriptionTestSupport {

    @Test
    void freeOrganizationIsLimitedInSeatsProfilesCardsTemplatesAndHistory() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createFreeOrganization(owner);
        mockMvc.perform(get(base(organizationId)).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.code").value("ORGANIZATION_FREE"))
                .andExpect(jsonPath("$.limits.maxSeats").value(3))
                .andExpect(jsonPath("$.limits.maxProfiles").value(2))
                .andExpect(jsonPath("$.limits.maxCards").value(3))
                .andExpect(jsonPath("$.usage.seats").value(1));

        invite(owner, organizationId, uniqueEmail());
        JsonNode second = readJson(invite(owner, organizationId, uniqueEmail())
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        invite(owner, organizationId, uniqueEmail()).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SEAT_LIMIT_REACHED"));
        mockMvc.perform(get(base(organizationId)).with(as(owner))).andExpect(jsonPath("$.usage.seats").value(3));

        clock.advance(Duration.ofDays(8));
        invite(owner, organizationId, uniqueEmail()).andExpect(status().isCreated());
        invite(owner, organizationId, uniqueEmail()).andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/organizations/{id}/invitations/{invitationId}/resend", organizationId,
                        second.get("id").asText()).with(as(owner)))
                .andExpect(jsonPath("$.code").value("SEAT_LIMIT_REACHED"));

        String profileId = idOf(createOrganizationProfileRequest(owner, organizationId));
        idOf(createOrganizationProfileRequest(owner, organizationId));
        createOrganizationProfileRequest(owner, organizationId).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFILE_QUOTA_EXCEEDED"));
        String cardId = idOf(createOrganizationCardRequest(owner, organizationId, profileId));
        idOf(createOrganizationCardRequest(owner, organizationId, profileId));
        idOf(createOrganizationCardRequest(owner, organizationId, profileId));
        createOrganizationCardRequest(owner, organizationId, profileId)
                .andExpect(jsonPath("$.code").value("CARD_QUOTA_EXCEEDED"));
        mockMvc.perform(post("/api/v1/cards/{id}/duplicate", cardId).with(as(owner)))
                .andExpect(jsonPath("$.code").value("CARD_QUOTA_EXCEEDED"));

        applyPremiumDesign(owner, organizationId).andExpect(jsonPath("$.code").value("TEMPLATE_PREMIUM"));
        mockMvc.perform(get("/api/v1/organizations/{id}/analytics", organizationId).with(as(owner))
                        .param("from", LocalDate.now(clock.withZone(ZoneOffset.UTC)).minusDays(60).toString()))
                .andExpect(jsonPath("$.code").value("ANALYTICS_HISTORY_LIMITED"));
    }

    @Test
    void ownersOrderBusinessSeatsCoveringCurrentUsage() throws Exception {
        UserSummary owner = createActiveUser();
        UserSummary admin = createActiveUser();
        UserSummary member = createActiveUser();
        UUID organizationId = createFreeOrganization(owner);
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        addMember(owner, organizationId, member, OrganizationRole.MEMBER);

        mockMvc.perform(get(base(organizationId)).with(as(admin))).andExpect(status().isForbidden());
        checkoutRequest(member, organizationId, "BUSINESS", "MONTHLY", 5).andExpect(status().isForbidden());
        mockMvc.perform(get(base(organizationId)).with(as(createActiveUser()))).andExpect(status().isNotFound());

        checkoutRequest(owner, organizationId, "BUSINESS", "MONTHLY", null)
                .andExpect(jsonPath("$.code").value("SEATS_REQUIRED"));
        checkoutRequest(owner, organizationId, "BUSINESS", "MONTHLY", 2)
                .andExpect(jsonPath("$.code").value("SEATS_BELOW_USAGE"));
        checkoutRequest(owner, organizationId, "ORGANIZATION_FREE", "MONTHLY", null)
                .andExpect(jsonPath("$.code").value("PLAN_NOT_PURCHASABLE"));
        checkoutRequest(owner, organizationId, "PRO", "MONTHLY", null).andExpect(status().isNotFound());

        JsonNode payment = checkout(owner, organizationId, "BUSINESS", "MONTHLY", 5);
        assertThat(payment.get("seats").asInt()).isEqualTo(5);
        assertThat(payment.get("amount").asLong()).isEqualTo(12500);
        assertThat(payment.get("organizationId").asText()).isEqualTo(organizationId.toString());
        confirm(payment);
        assertThat(mailer.lastSentTo(owner.email()).orElseThrow().text()).contains("Business", "est active");

        mockMvc.perform(get(base(organizationId)).with(as(owner)))
                .andExpect(jsonPath("$.plan.code").value("BUSINESS"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.seats").value(5))
                .andExpect(jsonPath("$.limits.maxSeats").value(5))
                .andExpect(jsonPath("$.limits.maxProfiles").value(5))
                .andExpect(jsonPath("$.limits.maxCards").value(10))
                .andExpect(jsonPath("$.limits.premiumTemplates").value(true))
                .andExpect(jsonPath("$.usage.seats").value(3));
        invite(owner, organizationId, uniqueEmail()).andExpect(status().isCreated());
        invite(owner, organizationId, uniqueEmail()).andExpect(status().isCreated());
        invite(owner, organizationId, uniqueEmail()).andExpect(jsonPath("$.code").value("SEAT_LIMIT_REACHED"));
        applyPremiumDesign(owner, organizationId).andExpect(status().isOk());

        mockMvc.perform(get(base(organizationId) + "/payments").with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].requestedBy").doesNotExist());
        mockMvc.perform(get("/api/v1/subscriptions/me/payments").with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void pendingInvitationsCannotExceedTheSeatsLeftAfterADowngrade() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createFreeOrganization(owner);
        subscribe(owner, organizationId, "BUSINESS", 5);
        mockMvc.perform(post(base(organizationId) + "/cancel").with(as(owner))).andExpect(status().isOk());

        clock.advance(Duration.ofDays(26));
        List<UserSummary> invitees = new ArrayList<>();
        List<String> invitations = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            UserSummary invitee = createActiveUser();
            invitees.add(invitee);
            invitations.add(readJson(invite(owner, organizationId, invitee.email())
                    .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText());
        }

        clock.advance(Duration.ofDays(6));
        mockMvc.perform(get(base(organizationId)).with(as(owner)))
                .andExpect(jsonPath("$.plan.code").value("ORGANIZATION_FREE"));
        accept(invitees.get(0), invitations.get(0)).andExpect(status().isOk());
        accept(invitees.get(1), invitations.get(1)).andExpect(status().isOk());
        accept(invitees.get(2), invitations.get(2)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SEAT_LIMIT_REACHED"));
    }

    private ResultActions invite(UserSummary actor, UUID organizationId, String email) throws Exception {
        return mockMvc.perform(post("/api/v1/organizations/{id}/invitations", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("email", email, "role", "MEMBER"))));
    }

    private ResultActions accept(UserSummary invitee, String invitationId) throws Exception {
        return mockMvc.perform(post("/api/v1/invitations/{id}/accept", invitationId).with(as(invitee)));
    }

    private ResultActions applyPremiumDesign(UserSummary actor, UUID organizationId) throws Exception {
        return mockMvc.perform(put("/api/v1/organizations/{id}/design", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("templateKey", "kayconnect-nuit"))));
    }
}
