package com.kayconnect.organizations.application;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.organizations.domain.Organization;

/**
 * Organisation vue par l'utilisateur courant, avec son rôle.
 *
 * @param logoUrl URL temporaire du logo, ou {@code null}
 */
public record OrganizationMembership(Organization organization, OrganizationRole myRole, String logoUrl) {
}
