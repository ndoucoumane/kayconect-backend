package com.kayconnect.authorization;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RolePermissionsTests {

    @Test
    void ownerHasEveryPermission() {
        assertThat(RolePermissions.permissionsOf(OrganizationRole.ORGANIZATION_OWNER))
                .containsExactlyInAnyOrderElementsOf(EnumSet.allOf(Permission.class));
    }

    @Test
    void adminManagesOrganizationAndMembersButNotOwners() {
        assertThat(RolePermissions.permissionsOf(OrganizationRole.ORGANIZATION_ADMIN)).containsExactlyInAnyOrder(
                Permission.ORGANIZATION_READ, Permission.ORGANIZATION_UPDATE,
                Permission.MEMBER_READ, Permission.MEMBER_MANAGE, Permission.ORGANIZATION_PROFILES_READ,
                Permission.INVITATION_MANAGE, Permission.ORGANIZATION_CARDS_MANAGE, Permission.BRANDING_MANAGE,
                Permission.TEAM_MANAGE, Permission.CONTACTS_COLLECT, Permission.CONTACTS_MANAGE, Permission.ANALYTICS_READ);
    }

    @Test
    void managerReadsAndOrganizesTeams() {
        assertThat(RolePermissions.permissionsOf(OrganizationRole.MANAGER))
                .containsExactlyInAnyOrder(Permission.ORGANIZATION_READ, Permission.MEMBER_READ, Permission.TEAM_MANAGE,
                        Permission.CONTACTS_COLLECT, Permission.CONTACTS_MANAGE, Permission.ANALYTICS_READ);
    }

    @Test
    void memberReadsAndCollectsContacts() {
        assertThat(RolePermissions.permissionsOf(OrganizationRole.MEMBER))
                .containsExactlyInAnyOrder(Permission.ORGANIZATION_READ, Permission.MEMBER_READ, Permission.CONTACTS_COLLECT);
    }

    @Test
    void viewerCanOnlyReadTheOrganization() {
        assertThat(RolePermissions.permissionsOf(OrganizationRole.VIEWER)).containsExactly(Permission.ORGANIZATION_READ);
    }

    @ParameterizedTest
    @EnumSource(OrganizationRole.class)
    void onlyOwnerAndAdminCanReadOrganizationProfiles(OrganizationRole role) {
        assertThat(RolePermissions.grants(role, Permission.ORGANIZATION_PROFILES_READ)).isEqualTo(
                role == OrganizationRole.ORGANIZATION_OWNER || role == OrganizationRole.ORGANIZATION_ADMIN);
    }

    @ParameterizedTest
    @EnumSource(OrganizationRole.class)
    void onlyOwnerCanManageOwners(OrganizationRole role) {
        assertThat(RolePermissions.grants(role, Permission.MEMBER_MANAGE_OWNERS))
                .isEqualTo(role == OrganizationRole.ORGANIZATION_OWNER);
    }

    @ParameterizedTest
    @EnumSource(OrganizationRole.class)
    void onlyOwnerManagesBilling(OrganizationRole role) {
        assertThat(RolePermissions.grants(role, Permission.BILLING_MANAGE))
                .isEqualTo(role == OrganizationRole.ORGANIZATION_OWNER);
    }

    @Test
    void missingRoleGrantsNothing() {
        assertThat(RolePermissions.grants(null, Permission.ORGANIZATION_READ)).isFalse();
    }
}
