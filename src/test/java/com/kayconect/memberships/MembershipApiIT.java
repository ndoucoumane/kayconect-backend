package com.kayconect.memberships;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.identity.UserStatus;
import com.kayconect.identity.UserSummary;
import com.kayconect.memberships.domain.Membership;
import com.kayconect.memberships.infrastructure.MembershipRepository;
import com.kayconect.support.ApiIntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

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
    void ownerAddsAndListsMembers() throws Exception {
        UserSummary member = createActiveUser();

        mockMvc.perform(post("/api/v1/organizations/{id}/members", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", member.email().toUpperCase(), "role", "MEMBER"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(member.id().toString()))
                .andExpect(jsonPath("$.email").value(member.email()))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.joinedAt").exists());

        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].userId").value(owner.id().toString()))
                .andExpect(jsonPath("$.content[0].role").value("ORGANIZATION_OWNER"))
                .andExpect(jsonPath("$.content[1].userId").value(member.id().toString()));
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).param("role", "MEMBER").with(as(owner)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].userId").value(member.id().toString()));
    }

    @Test
    void userCannotBeAddedTwice() throws Exception {
        UserSummary member = createActiveUser();
        addMember(owner, organizationId, member, OrganizationRole.MEMBER);

        addRequest(owner, member.email(), OrganizationRole.VIEWER)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBERSHIP_ALREADY_EXISTS"));
    }

    @Test
    void unknownEmailIsNotFound() throws Exception {
        addRequest(owner, uniqueEmail(), OrganizationRole.MEMBER)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void suspendedOrDeactivatedAccountsCannotJoin() throws Exception {
        for (UserStatus status : new UserStatus[] {UserStatus.SUSPENDED, UserStatus.DEACTIVATED}) {
            addRequest(owner, createUser(status).email(), OrganizationRole.MEMBER)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("USER_NOT_ELIGIBLE"));
        }
    }

    @Test
    void pendingAccountCanBeAdded() throws Exception {
        addRequest(owner, createUser(UserStatus.PENDING_VERIFICATION).email(), OrganizationRole.MEMBER)
                .andExpect(status().isCreated());
    }

    @Test
    void invalidRoleIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/organizations/{id}/members", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", createActiveUser().email(), "role", "SUPER_ADMIN"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/organizations/{id}/members", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("email", "invalid"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void adminManagesMembersButCannotGrantOwnership() throws Exception {
        UserSummary admin = createActiveUser();
        addMember(owner, organizationId, admin, OrganizationRole.ORGANIZATION_ADMIN);
        UserSummary member = createActiveUser();

        UUID membershipId = addMember(admin, organizationId, member, OrganizationRole.MEMBER);
        changeRole(admin, membershipId, OrganizationRole.MANAGER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"));

        changeRole(admin, membershipId, OrganizationRole.ORGANIZATION_OWNER)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
        addRequest(admin, createActiveUser().email(), OrganizationRole.ORGANIZATION_OWNER)
                .andExpect(status().isForbidden());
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

        addRequest(manager, createActiveUser().email(), OrganizationRole.MEMBER).andExpect(status().isForbidden());
        changeRole(manager, viewerMembershipId, OrganizationRole.MEMBER).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationId, viewerMembershipId).with(as(manager)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).with(as(manager)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId).with(as(viewer)))
                .andExpect(status().isForbidden());
    }

    @Test
    void lastOwnerCannotBeDemotedOrRemoved() throws Exception {
        UUID ownerMembershipId = membershipOf(owner).getId();

        changeRole(owner, ownerMembershipId, OrganizationRole.ORGANIZATION_ADMIN)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_OWNER_REQUIRED"));
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{m}", organizationId, ownerMembershipId).with(as(owner)))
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
    void removedMemberLosesAccessAndHistoryIsKept() throws Exception {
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

        addRequest(owner, member.email(), OrganizationRole.VIEWER).andExpect(status().isCreated());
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

    private ResultActions addRequest(UserSummary actor, String email, OrganizationRole role) throws Exception {
        return mockMvc.perform(post("/api/v1/organizations/{id}/members", organizationId).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "role", role.name()))));
    }

    private ResultActions changeRole(UserSummary actor, UUID membershipId, OrganizationRole role) throws Exception {
        return mockMvc.perform(patch("/api/v1/organizations/{id}/members/{m}", organizationId, membershipId)
                .with(as(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("role", role.name()))));
    }
}
