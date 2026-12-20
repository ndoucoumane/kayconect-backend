package com.kayconnect.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.common.exception.ForbiddenException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.exception.UnauthorizedException;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AuthorizationServiceIT extends ApiIntegrationTest {

    @Autowired
    private AuthorizationService authorizationService;

    @Test
    void anonymousRequestIsUnauthorized() {
        assertThatThrownBy(() -> authorizationService.personalContext())
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void unknownPrincipalIsUnauthorized() throws Exception {
        UserSummary ghost = new UserSummary(UUID.randomUUID(), "ghost@kayconnect.test", "G", "H", null,
                UserStatus.ACTIVE, PlatformRole.NONE, "fr", null, null);

        assertThatThrownBy(() -> runAs(ghost, authorizationService::personalContext))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void activeUserGetsPersonalContext() throws Exception {
        UserSummary user = createActiveUser();

        TenantContext context = runAs(user, authorizationService::personalContext);

        assertThat(context.type()).isEqualTo(TenantContextType.PERSONAL);
        assertThat(context.userId()).isEqualTo(user.id());
    }

    @Test
    void inactiveAccountsCannotAct() {
        for (UserStatus status : new UserStatus[] {
                UserStatus.PENDING_VERIFICATION, UserStatus.SUSPENDED, UserStatus.DEACTIVATED}) {
            UserSummary user = createUser(status);
            assertThatThrownBy(() -> runAs(user, authorizationService::personalContext))
                    .isInstanceOf(ForbiddenException.class)
                    .extracting("code").isEqualTo("ACCOUNT_NOT_ACTIVE");
        }
    }

    @Test
    void organizationContextCarriesTheMembershipRole() throws Exception {
        UserSummary owner = createActiveUser();
        UserSummary viewer = createActiveUser();
        UUID organizationId = createOrganization(owner);
        addMember(owner, organizationId, viewer, OrganizationRole.VIEWER);

        TenantContext context = runAs(viewer, () -> authorizationService.organizationContext(organizationId));

        assertThat(context.type()).isEqualTo(TenantContextType.ORGANIZATION);
        assertThat(context.organizationId()).isEqualTo(organizationId);
        assertThat(context.role()).isEqualTo(OrganizationRole.VIEWER);
        assertThatThrownBy(() -> runAs(viewer,
                () -> authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_UPDATE)))
                .isInstanceOf(ForbiddenException.class)
                .extracting("code").isEqualTo("PERMISSION_DENIED");
    }

    @Test
    void nonMemberCannotResolveOrganizationContext() throws Exception {
        UserSummary owner = createActiveUser();
        UserSummary outsider = createActiveUser();
        UUID organizationId = createOrganization(owner);

        assertThatThrownBy(() -> runAs(outsider, () -> authorizationService.organizationContext(organizationId)))
                .isInstanceOf(ResourceNotFoundException.class)
                .extracting("code").isEqualTo("ORGANIZATION_NOT_FOUND");
    }

    @Test
    void platformContextIsReservedToSuperAdmin() throws Exception {
        UserSummary user = createActiveUser();
        UserSummary superAdmin = userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);

        assertThatThrownBy(() -> runAs(user, authorizationService::platformContext))
                .isInstanceOf(ForbiddenException.class)
                .extracting("code").isEqualTo("PLATFORM_ACCESS_DENIED");
        assertThat(runAs(superAdmin, authorizationService::platformContext).type())
                .isEqualTo(TenantContextType.PLATFORM);
    }

    @Test
    void superAdminHasNoImplicitAccessToOrganizationData() throws Exception {
        UserSummary owner = createActiveUser();
        UserSummary superAdmin = userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);
        UUID organizationId = createOrganization(owner);

        assertThatThrownBy(() -> runAs(superAdmin, () -> authorizationService.organizationContext(organizationId)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
