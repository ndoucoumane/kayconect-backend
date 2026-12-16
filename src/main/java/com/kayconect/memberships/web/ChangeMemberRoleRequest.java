package com.kayconect.memberships.web;

import com.kayconect.authorization.OrganizationRole;
import jakarta.validation.constraints.NotNull;

public record ChangeMemberRoleRequest(@NotNull OrganizationRole role) {
}
