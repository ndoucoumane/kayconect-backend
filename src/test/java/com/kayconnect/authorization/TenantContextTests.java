package com.kayconnect.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TenantContextTests {

    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();

    @Test
    void personalAndPlatformContextsGrantNoOrganizationPermission() {
        assertThat(TenantContext.personal(userId).hasPermission(Permission.ORGANIZATION_READ)).isFalse();
        assertThat(TenantContext.platform(userId).hasPermission(Permission.ORGANIZATION_READ)).isFalse();
        assertThat(TenantContext.personal(userId).organization()).isEmpty();
    }

    @Test
    void organizationContextGrantsPermissionsOfItsRole() {
        TenantContext context = TenantContext.organization(userId, organizationId, OrganizationRole.VIEWER);

        assertThat(context.hasPermission(Permission.ORGANIZATION_READ)).isTrue();
        assertThat(context.hasPermission(Permission.ORGANIZATION_UPDATE)).isFalse();
        assertThat(context.organization()).contains(organizationId);
    }

    @Test
    void organizationContextRequiresOrganizationAndRole() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> new TenantContext(TenantContextType.ORGANIZATION, userId, null, OrganizationRole.MEMBER));
        assertThatIllegalArgumentException().isThrownBy(
                () -> new TenantContext(TenantContextType.ORGANIZATION, userId, organizationId, null));
        assertThatIllegalArgumentException().isThrownBy(
                () -> new TenantContext(TenantContextType.PERSONAL, userId, organizationId, OrganizationRole.MEMBER));
    }
}
