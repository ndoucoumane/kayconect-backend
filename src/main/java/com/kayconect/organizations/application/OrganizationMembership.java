package com.kayconect.organizations.application;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.organizations.domain.Organization;

/**
 * Organisation vue par l'utilisateur courant, avec son rôle.
 */
public record OrganizationMembership(Organization organization, OrganizationRole myRole) {
}
