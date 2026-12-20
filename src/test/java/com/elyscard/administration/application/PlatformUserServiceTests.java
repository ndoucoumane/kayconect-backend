package com.elyscard.administration.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.elyscard.audit.AuditLog;
import com.elyscard.authorization.AuthorizationService;
import com.elyscard.authorization.TenantContext;
import com.elyscard.authorization.TenantContextType;
import com.elyscard.common.exception.BusinessRuleException;
import com.elyscard.identity.PlatformRole;
import com.elyscard.identity.UserService;
import com.elyscard.identity.UserStatus;
import com.elyscard.identity.UserSummary;
import com.elyscard.memberships.MembershipService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlatformUserServiceTests {

    private final UUID adminId = UUID.randomUUID();
    private final UUID otherAdminId = UUID.randomUUID();
    private final UserService userService = mock(UserService.class);
    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final PlatformUserService service = new PlatformUserService(userService, mock(MembershipService.class),
            authorizationService, mock(AuditLog.class));

    PlatformUserServiceTests() {
        when(authorizationService.platformContext())
                .thenReturn(new TenantContext(TenantContextType.PLATFORM, adminId, null, null));
    }

    @Test
    void theLastActiveSuperAdminCanNeitherLoseTheRoleNorBeSuspended() {
        when(userService.getUser(otherAdminId)).thenReturn(superAdmin(otherAdminId));
        when(userService.lockActiveSuperAdmins()).thenReturn(List.of(otherAdminId));

        assertThatThrownBy(() -> service.changePlatformRole(otherAdminId, PlatformRole.NONE, null))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("au moins un administrateur");
        assertThatThrownBy(() -> service.suspend(otherAdminId, null))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("au moins un administrateur");
        verify(userService, never()).changePlatformRole(any(), any());
        verify(userService, never()).changeStatus(any(), any());
    }

    @Test
    void anAdministratorNeverAdministersTheirOwnAccount() {
        assertThatThrownBy(() -> service.deactivate(adminId, null))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("propre compte");
        verify(userService, never()).changeStatus(any(), any());
    }

    private static UserSummary superAdmin(UUID id) {
        return new UserSummary(id, "admin@elyscard.test", "Awa", "Diop", null, UserStatus.ACTIVE,
                PlatformRole.SUPER_ADMIN, "fr", Instant.now(), Instant.now());
    }
}
