package com.kayconnect.memberships.web;

import com.kayconnect.authorization.OrganizationRole;
import jakarta.validation.constraints.NotNull;

public record ChangeMemberRoleRequest(@NotNull OrganizationRole role) {
}
