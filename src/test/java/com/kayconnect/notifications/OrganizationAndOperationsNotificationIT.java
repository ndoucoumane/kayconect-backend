package com.kayconnect.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.mailing.MailMessage;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Notifications d'organisation (invitations, départs, attribution de carte) et administratives.
 */
class OrganizationAndOperationsNotificationIT extends NotificationTestSupport {

    @Test
    void theInviterLearnsWhetherTheInvitationWasAcceptedOrDeclined() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        UserSummary joiner = createActiveUser();
        addMember(owner, organizationId, joiner, OrganizationRole.MEMBER);

        MailMessage accepted = mailer.lastSentTo(owner.email()).orElseThrow();
        assertThat(accepted.subject()).contains("a rejoint");
        assertThat(accepted.text()).contains(joiner.email()).contains("membre");

        UserSummary refuser = createActiveUser();
        String invitationId = invite(owner, organizationId, refuser.email(), OrganizationRole.MEMBER).get("id").asText();
        mockMvc.perform(post("/api/v1/invitations/{id}/decline", invitationId).with(as(refuser)))
                .andExpect(status().isOk());
        MailMessage declined = mailer.lastSentTo(owner.email()).orElseThrow();
        assertThat(declined.subject()).isEqualTo("KayConnect — Invitation déclinée");
        assertThat(declined.text()).contains(refuser.email());
    }

    @Test
    void managersAreToldWhenACollaboratorLeavesOrIsRemoved() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        UserSummary admin = createActiveUser();
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        UserSummary member = createActiveUser();
        UUID membershipId = addMember(owner, organizationId, member, OrganizationRole.MEMBER);
        UserSummary viewer = createActiveUser();
        addMember(owner, organizationId, viewer, OrganizationRole.VIEWER);
        int viewerMails = mailer.sentTo(viewer.email()).size();

        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{membershipId}", organizationId, membershipId)
                .with(as(owner))).andExpect(status().isNoContent());
        assertThat(mailer.lastSentTo(owner.email()).orElseThrow().text()).contains("a été retiré(e)");
        assertThat(mailer.lastSentTo(admin.email()).orElseThrow().subject()).contains("Départ d'un collaborateur");
        assertThat(mailer.sentTo(member.email())).noneMatch(mail -> mail.subject().contains("Départ"));

        mockMvc.perform(post("/api/v1/organizations/{id}/members/me/leave", organizationId).with(as(admin)))
                .andExpect(status().isNoContent());
        assertThat(mailer.lastSentTo(owner.email()).orElseThrow().text()).contains("a quitté");
        assertThat(mailer.sentTo(viewer.email())).hasSize(viewerMails);
    }

    @Test
    void aCollaboratorIsToldWhenACardIsAssignedToThem() throws Exception {
        UserSummary owner = createActiveUser();
        UUID organizationId = createOrganization(owner);
        UserSummary member = createActiveUser();
        UUID membershipId = addMember(owner, organizationId, member, OrganizationRole.MEMBER);
        JsonNode card = organizationCard(owner, organizationId);
        int before = mailer.sentTo(member.email()).size();

        mockMvc.perform(put("/api/v1/organizations/{id}/cards/{cardId}/holder", organizationId, card.get("id").asText())
                        .with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("membershipId", membershipId.toString()))))
                .andExpect(status().isOk());
        assertThat(mailer.sentTo(member.email())).hasSize(before + 1);
        MailMessage assigned = mailer.lastSentTo(member.email()).orElseThrow();
        assertThat(assigned.subject()).contains("vous est attribuée");
        assertThat(assigned.text()).contains("Carte salarié").contains("/cards/assigned");

        mockMvc.perform(put("/api/v1/organizations/{id}/cards/{cardId}/holder", organizationId, card.get("id").asText())
                        .with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("membershipId", membershipId.toString()))))
                .andExpect(status().isOk());
        assertThat(mailer.sentTo(member.email())).as("même titulaire : pas de nouvel email").hasSize(before + 1);
    }

    @Test
    void operationsAreToldOfManualPaymentsToConfirmAndOrdersToProduce() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 5);
        UserSummary customer = createActiveUser();
        JsonNode order = order(customer, pickupOrder(List.of(item(product, 2, personalCard(customer)))));

        MailMessage pending = mailer.lastSentTo(OPS).orElseThrow();
        assertThat(pending.subject()).isEqualTo("KayConnect — Règlement attendu " + order.get("reference").asText());
        assertThat(pending.text()).contains("10 000 XOF");

        ok(confirmRequest(admin, order));
        MailMessage toProduce = mailer.lastSentTo(OPS).orElseThrow();
        assertThat(toProduce.subject()).contains(order.get("reference").asText()).contains("à fabriquer");
        assertThat(toProduce.text()).contains("2 carte(s)");

        UserSummary subscriber = createActiveUser();
        mockMvc.perform(post("/api/v1/subscriptions/me/checkout").with(as(subscriber))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("planCode", "PRO", "billingPeriod", "MONTHLY"))))
                .andExpect(status().isCreated());
        assertThat(mailer.lastSentTo(OPS).orElseThrow().text()).contains("Pro").contains("3 000 XOF");

        int opsMails = mailer.sentTo(OPS).size();
        UserSummary onlineCustomer = createActiveUser();
        Map<String, Object> onlineOrder = pickupOrder(List.of(item(product, 1, personalCard(onlineCustomer))));
        onlineOrder.put("paymentProvider", "testpay");
        order(onlineCustomer, onlineOrder);
        assertThat(mailer.sentTo(OPS)).as("règlement en ligne : rien à confirmer").hasSize(opsMails);
    }
}
