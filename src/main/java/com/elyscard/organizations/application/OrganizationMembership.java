package com.elyscard.organizations.application;

import com.elyscard.authorization.OrganizationRole;
import com.elyscard.organizations.domain.Organization;

/**
 * Organisation vue par l'utilisateur courant, avec son rôle.
 *
 * @param logoUrl URL temporaire du logo, ou {@code null}
 */
public record OrganizationMembership(Organization organization, OrganizationRole myRole, String logoUrl) {
}
