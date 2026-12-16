package com.kayconect.organizations.application;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.organizations.domain.Organization;

/**
 * Organisation vue par l'utilisateur courant, avec son rôle.
 *
 * @param logoUrl URL temporaire du logo, ou {@code null}
 */
public record OrganizationMembership(Organization organization, OrganizationRole myRole, String logoUrl) {
}
