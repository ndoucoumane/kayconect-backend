/**
 * Module Authorization : contexte tenant (PERSONAL, ORGANIZATION, PLATFORM), rôles d'organisation,
 * permissions et contrôle d'accès côté backend.
 *
 * <p>Ce module ne dépend pas du module Memberships : il obtient le rôle d'un utilisateur via le
 * port {@link com.kayconect.authorization.OrganizationRoleProvider}, implémenté par Memberships.
 */
package com.kayconect.authorization;
