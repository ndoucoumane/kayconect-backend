package com.kayconnect.memberships;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authentication.application.AccountEmail;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.mailing.MailMessage;
import com.kayconnect.support.ApiIntegrationTest;
import com.kayconnect.support.CapturingAccountEmailSender;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class InvitationApiIT extends ApiIntegrationTest {

    private UserSummary owner;
    private UUID organizationId;

    @BeforeEach
    void createOrganization() throws Exception {
        owner = createActiveUser();
        organizationId = createOrganization(owner);
    }

    @Test
    void invitationIsEmailedAndAcceptedWithTheExpectedRole() throws Exception {
        UserSummary invitee = createActiveUser();

        JsonNode invitation = invite(owner, organizationId, invitee.email().toUpperCase(), OrganizationRole.MANAGER);
        assertThat(invitation.get("status").asText()).isEqualTo("PENDING");
        assertThat(invitation.get("email").asText()).isEqualTo(invitee.email());
        assertThat(invitation.has("token")).isFalse();

        MailMessage mail = mailer.lastSentTo(invitee.email()).orElseThrow();
        assertThat(mail.subject()).startsWith("KayConnect — Invitation à rejoindre Org ");
        assertThat(mail.text()).contains("Awa Diop vous invite").contains("en tant que manager")
                .contains("https://app.kayconnect.test/invitations/accept?token=");

        mockMvc.perform(get("/api/v1/invitations").with(as(invitee)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].organizationName").exists());
        mockMvc.perform(post("/api/v1/invitations/{id}/accept", invitation.get("id").asText()).with(as(invitee)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(invitee)))
                .andExpect(jsonPath("$.myRole").value("MANAGER"));
        mockMvc.perform(post("/api/v1/invitations/{id}/accept", invitation.get("id").asText()).with(as(invitee)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVITATION_NOT_PENDING"));
    }

    @Test
    void someoneWithoutAccountRegistersThenAcceptsThroughTheLink() throws Exception {
        String email = uniqueEmail();
        invite(owner, organizationId, email, OrganizationRole.MEMBER);
        String token = mailer.lastTokenSentTo(email);

        register(email);
        String verification = CapturingAccountEmailSender.tokenOf(
                mailbox.lastSentTo(email, AccountEmail.Type.EMAIL_VERIFICATION).orElseThrow());
        JsonNode beforeVerification = login(email, PASSWORD);
        resolve(bearer(beforeVerification), token).andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("token", verification)))).andExpect(status().isNoContent());
        JsonNode tokens = login(email, PASSWORD);
        String invitationId = readJson(resolve(bearer(tokens), token)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(post("/api/v1/invitations/{id}/accept", invitationId).with(bearer(tokens)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/organizations").with(bearer(tokens)))
                .andExpect(jsonPath("$.content[0].id").value(organizationId.toString()));
    }

    @Test
    void invitationIsReservedToItsRecipient() throws Exception {
        UserSummary invitee = createActiveUser();
        UserSummary intruder = createActiveUser();
        String id = invite(owner, organizationId, invitee.email(), OrganizationRole.ORGANIZATION_ADMIN).get("id").asText();
        String token = mailer.lastTokenSentTo(invitee.email());

        mockMvc.perform(post("/api/v1/invitations/{id}/accept", id).with(as(intruder)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVITATION_NOT_FOUND"));
        resolve(as(intruder), token).andExpect(status().isNotFound());
        resolve(as(invitee), "jeton-inconnu").andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/invitations").with(as(intruder))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(intruder)))
                .andExpect(status().isNotFound());
    }

    @Test
    void invitationRulesPreventDuplicatesAndPrivilegeEscalation() throws Exception {
        UserSummary admin = createActiveUser();
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        String email = uniqueEmail();
        invite(admin, organizationId, email, OrganizationRole.MEMBER);

        inviteRequest(admin, email, OrganizationRole.VIEWER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVITATION_ALREADY_PENDING"));
        inviteRequest(admin, admin.email(), OrganizationRole.MEMBER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_MEMBER"));
        inviteRequest(admin, uniqueEmail(), OrganizationRole.ORGANIZATION_OWNER)
                .andExpect(status().isForbidden());
        inviteRequest(owner, uniqueEmail(), OrganizationRole.ORGANIZATION_OWNER)
                .andExpect(status().isCreated());
        inviteRequest(owner, "pas-un-email", OrganizationRole.MEMBER).andExpect(status().isBadRequest());
    }

    @Test
    void resendIssuesANewLinkAndIsThrottled() throws Exception {
        UserSummary invitee = createActiveUser();
        String id = invite(owner, organizationId, invitee.email(), OrganizationRole.MEMBER).get("id").asText();
        String firstToken = mailer.lastTokenSentTo(invitee.email());

        resend(id).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVITATION_RECENTLY_SENT"));
        clock.advance(Duration.ofSeconds(61));
        resend(id).andExpect(status().isOk());
        String secondToken = mailer.lastTokenSentTo(invitee.email());

        assertThat(secondToken).isNotEqualTo(firstToken);
        resolve(as(invitee), firstToken).andExpect(status().isNotFound());
        resolve(as(invitee), secondToken).andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void revokedOrExpiredInvitationsCannotBeAccepted() throws Exception {
        UserSummary revokedInvitee = createActiveUser();
        String revoked = invite(owner, organizationId, revokedInvitee.email(), OrganizationRole.MEMBER).get("id").asText();
        mockMvc.perform(post("/api/v1/organizations/{org}/invitations/{id}/revoke", organizationId, revoked).with(as(owner)))
                .andExpect(jsonPath("$.status").value("REVOKED"));
        mockMvc.perform(post("/api/v1/invitations/{id}/accept", revoked).with(as(revokedInvitee)))
                .andExpect(jsonPath("$.code").value("INVITATION_NOT_PENDING"));

        UserSummary lateInvitee = createActiveUser();
        String expiring = invite(owner, organizationId, lateInvitee.email(), OrganizationRole.MEMBER).get("id").asText();
        clock.advance(Duration.ofDays(8));
        mockMvc.perform(post("/api/v1/invitations/{id}/accept", expiring).with(as(lateInvitee)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVITATION_EXPIRED"));
        mockMvc.perform(get("/api/v1/organizations/{org}/invitations", organizationId).param("status", "PENDING")
                        .with(as(owner)))
                .andExpect(jsonPath("$.content[?(@.id == '" + expiring + "')].status").value("EXPIRED"));

        invite(owner, organizationId, lateInvitee.email(), OrganizationRole.MEMBER);
    }

    @Test
    void invitationCanBeDeclined() throws Exception {
        UserSummary invitee = createActiveUser();
        String id = invite(owner, organizationId, invitee.email(), OrganizationRole.MEMBER).get("id").asText();

        mockMvc.perform(post("/api/v1/invitations/{id}/decline", id).with(as(invitee)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));
        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(invitee)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unverifiedOrSuspendedAccountsCannotAccept() throws Exception {
        for (UserStatus status : new UserStatus[] {UserStatus.PENDING_VERIFICATION, UserStatus.SUSPENDED}) {
            UserSummary invitee = createUser(status);
            String id = invite(owner, organizationId, invitee.email(), OrganizationRole.MEMBER).get("id").asText();
            mockMvc.perform(post("/api/v1/invitations/{id}/accept", id).with(as(invitee)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVE"));
        }
    }

    @Test
    void invitationsOfAnotherOrganizationAreInaccessible() throws Exception {
        UserSummary otherOwner = createActiveUser();
        UUID otherOrganization = createOrganization(otherOwner);
        String id = invite(otherOwner, otherOrganization, uniqueEmail(), OrganizationRole.MEMBER).get("id").asText();

        mockMvc.perform(post("/api/v1/organizations/{org}/invitations/{id}/revoke", organizationId, id).with(as(owner)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/organizations/{org}/invitations/{id}/revoke", otherOrganization, id).with(as(owner)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/organizations/{org}/invitations", otherOrganization).with(as(owner)))
                .andExpect(status().isNotFound());
    }

    private ResultActions inviteRequest(UserSummary actor, String email, OrganizationRole role) throws Exception {
        return mockMvc.perform(post("/api/v1/organizations/{id}/invitations", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("email", email, "role", role.name()))));
    }

    private ResultActions resend(String invitationId) throws Exception {
        return mockMvc.perform(post("/api/v1/organizations/{org}/invitations/{id}/resend", organizationId, invitationId)
                .with(as(owner)));
    }

    private ResultActions resolve(RequestPostProcessor user, String token)
            throws Exception {
        return mockMvc.perform(post("/api/v1/invitations/resolve").with(user)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("token", token))));
    }
}
