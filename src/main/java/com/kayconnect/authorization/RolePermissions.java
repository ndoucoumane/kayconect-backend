package com.kayconnect.authorization;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Matrice centralisée rôle → permissions.
 */
public final class RolePermissions {

    private static final Map<OrganizationRole, Set<Permission>> MATRIX = new EnumMap<>(OrganizationRole.class);

    static {
        MATRIX.put(OrganizationRole.ORGANIZATION_OWNER, EnumSet.allOf(Permission.class));
        MATRIX.put(OrganizationRole.ORGANIZATION_ADMIN, EnumSet.of(
                Permission.ORGANIZATION_READ,
                Permission.ORGANIZATION_UPDATE,
                Permission.MEMBER_READ,
                Permission.MEMBER_MANAGE,
                Permission.ORGANIZATION_PROFILES_READ,
                Permission.INVITATION_MANAGE,
                Permission.ORGANIZATION_CARDS_MANAGE,
                Permission.BRANDING_MANAGE,
                Permission.TEAM_MANAGE,
                Permission.CONTACTS_COLLECT,
                Permission.CONTACTS_MANAGE,
                Permission.ANALYTICS_READ));
        MATRIX.put(OrganizationRole.MANAGER, EnumSet.of(
                Permission.ORGANIZATION_READ, Permission.MEMBER_READ, Permission.TEAM_MANAGE,
                Permission.CONTACTS_COLLECT, Permission.CONTACTS_MANAGE, Permission.ANALYTICS_READ));
        MATRIX.put(OrganizationRole.MEMBER, EnumSet.of(
                Permission.ORGANIZATION_READ, Permission.MEMBER_READ, Permission.CONTACTS_COLLECT));
        MATRIX.put(OrganizationRole.VIEWER, EnumSet.of(Permission.ORGANIZATION_READ));
    }

    private RolePermissions() {
    }

    public static boolean grants(OrganizationRole role, Permission permission) {
        return role != null && MATRIX.get(role).contains(permission);
    }

    public static Set<Permission> permissionsOf(OrganizationRole role) {
        return Set.copyOf(MATRIX.get(role));
    }
}
