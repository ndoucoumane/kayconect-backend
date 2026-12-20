package com.kayconnect.authorization;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Contexte vérifié dans lequel s'exécute une opération. Il n'est construit que par
 * {@link AuthorizationService}, après contrôle de l'identité et de l'appartenance.
 */
public record TenantContext(TenantContextType type, UUID userId, UUID organizationId, OrganizationRole role) {

    public TenantContext {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(userId, "userId");
        if ((type == TenantContextType.ORGANIZATION) != (organizationId != null && role != null)) {
            throw new IllegalArgumentException("organizationId and role are required only in ORGANIZATION context");
        }
    }

    static TenantContext personal(UUID userId) {
        return new TenantContext(TenantContextType.PERSONAL, userId, null, null);
    }

    static TenantContext organization(UUID userId, UUID organizationId, OrganizationRole role) {
        return new TenantContext(TenantContextType.ORGANIZATION, userId, organizationId, role);
    }

    static TenantContext platform(UUID userId) {
        return new TenantContext(TenantContextType.PLATFORM, userId, null, null);
    }

    public boolean hasPermission(Permission permission) {
        return type == TenantContextType.ORGANIZATION && RolePermissions.grants(role, permission);
    }

    public Optional<UUID> organization() {
        return Optional.ofNullable(organizationId);
    }
}
