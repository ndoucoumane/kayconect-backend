package com.elyscard.memberships.web;

import com.elyscard.authorization.OrganizationRole;
import jakarta.validation.constraints.NotNull;

public record ChangeMemberRoleRequest(@NotNull OrganizationRole role) {
}
