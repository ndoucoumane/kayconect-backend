package com.kayconnect.memberships;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.memberships.domain.Membership;
import com.kayconnect.memberships.infrastructure.MembershipRepository;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Gestion des membres (rôles, retrait, départ). L'entrée dans une organisation passe par
 * invitation : voir {@code InvitationApiIT}.
 */
class MembershipApiIT extends ApiIntegrationTest {

    @Autowired
    private MembershipRepository membershipRepository;

    private UserSummary owner;
    private UUID organizationId;

    @BeforeEach
    void createOrganizationWithOwner() throws Exception {
        owner = createActiveUser();
        organizationId = createOrganization(owner);
    }

    @Test
    void listsMembersWithRoleFilter() throws Exception {
        UserSummary member = createActiveUser();
        addMember(owner, organizationId, member, OrganizationRole.MEMBER);

        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].userId").value(owner.id().toString()))
                .andExpect(jsonPath("$.content[0].role").value("ORGANIZATION_OWNER"))
                .andExpect(jsonPath("$.content[1].email").value(member.email()))
                .andExpect(jsonPath("$.content[1].teams", hasSize(0)));
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).param("role", "MEMBER").with(as(owner)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].userId").value(member.id().toString()));
    }

    @Test
    void directAdditionIsNoLongerPossible() throws Exception {
        mockMvc.perform(post("/api/v1/organizations/{id}/members", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", createActiveUser().email(), "role", "MEMBER"))))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void adminManagesRolesButCannotGrantOwnership() throws Exception {
        UserSummary admin = createActiveUser();
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        UUID membershipId = addMember(admin, organizationId, createActiveUser(), OrganizationRole.MEMBER);

        changeRole(admin, membershipId, OrganizationRole.MANAGER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"));
        changeRole(admin, membershipId, OrganizationRole.ORGANIZATION_OWNER)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
    }

    @Test
    void adminCannotDemoteOrRemoveAnOwner() throws Exception {
        UserSummary admin = createActiveUser();
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        UUID ownerMembershipId = membershipOf(owner).getId();

        changeRole(admin, ownerMembershipId, OrganizationRole.MEMBER).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationId, ownerMembershipId).with(as(admin)))
                .andExpect(status().isForbidden());
        assertThat(membershipOf(owner).getRole()).isEqualTo(OrganizationRole.ORGANIZATION_OWNER);
    }

    @Test
    void membersWithoutManagePermissionCannotManage() throws Exception {
        UserSummary manager = createActiveUser();
        UserSummary viewer = createActiveUser();
        addMember(owner, organizationId, manager, OrganizationRole.MANAGER);
        UUID viewerMembershipId = addMember(owner, organizationId, viewer, OrganizationRole.VIEWER);

        mockMvc.perform(post("/api/v1/organizations/{id}/invitations", organizationId).with(as(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", uniqueEmail(), "role", "MEMBER"))))
                .andExpect(status().isForbidden());
        changeRole(manager, viewerMembershipId, OrganizationRole.MEMBER).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationId, viewerMembershipId).with(as(manager)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).with(as(manager)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).with(as(viewer)))
                .andExpect(status().isForbidden());
    }

    @Test
    void lastOwnerCannotBeDemotedRemovedOrLeave() throws Exception {
        UUID ownerMembershipId = membershipOf(owner).getId();

        changeRole(owner, ownerMembershipId, OrganizationRole.ORGANIZATION_ADMIN)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_OWNER_REQUIRED"));
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationId, ownerMembershipId).with(as(owner)))
                .andExpect(jsonPath("$.code").value("LAST_OWNER_REQUIRED"));
        mockMvc.perform(post("/api/v1/organizations/{id}/members/me/leave", organizationId).with(as(owner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_OWNER_REQUIRED"));
    }

    @Test
    void organizationCanHaveSeveralOwners() throws Exception {
        UserSummary coOwner = createActiveUser();
        UUID coOwnerMembershipId = addMember(owner, organizationId, coOwner, OrganizationRole.ORGANIZATION_OWNER);

        changeRole(coOwner, membershipOf(owner).getId(), OrganizationRole.ORGANIZATION_ADMIN)
                .andExpect(status().isOk());
        changeRole(coOwner, coOwnerMembershipId, OrganizationRole.MEMBER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_OWNER_REQUIRED"));
    }

    @Test
    void removedMemberLosesAccessAndCanBeInvitedAgain() throws Exception {
        UserSummary member = createActiveUser();
        UUID membershipId = addMember(owner, organizationId, member, OrganizationRole.MEMBER);

        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationId, membershipId).with(as(owner)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(member)))
                .andExpect(status().isNotFound());
        Membership removed = membershipRepository.findById(membershipId).orElseThrow();
        assertThat(removed.getStatus()).isEqualTo(MembershipStatus.REMOVED);
        assertThat(removed.getRemovedAt()).isNotNull();
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationId, membershipId).with(as(owner)))
                .andExpect(status().isNotFound());

        addMember(owner, organizationId, member, OrganizationRole.VIEWER);
    }

    @Test
    void memberCanLeaveTheOrganization() throws Exception {
        UserSummary member = createActiveUser();
        addMember(owner, organizationId, member, OrganizationRole.ORGANIZATION_ADMIN);

        mockMvc.perform(post("/api/v1/organizations/{id}/members/me/leave", organizationId).with(as(member)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(member)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/organizations/{id}/members/me/leave", organizationId).with(as(member)))
                .andExpect(status().isNotFound());
    }

    @Test
    void suspendedMemberLosesAccess() throws Exception {
        UserSummary member = createActiveUser();
        addMember(owner, organizationId, member, OrganizationRole.ORGANIZATION_ADMIN);
        userService.changeStatus(member.id(), UserStatus.SUSPENDED);

        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(member)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVE"));
    }

    private Membership membershipOf(UserSummary user) {
        return membershipRepository
                .findByOrganizationIdAndUserIdAndStatus(organizationId, user.id(), MembershipStatus.ACTIVE)
                .orElseThrow();
    }

    private ResultActions changeRole(UserSummary actor, UUID membershipId, OrganizationRole role) throws Exception {
        return mockMvc.perform(patch("/api/v1/organizations/{id}/members/{m}", organizationId, membershipId)
                .with(as(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("role", role.name()))));
    }
}
