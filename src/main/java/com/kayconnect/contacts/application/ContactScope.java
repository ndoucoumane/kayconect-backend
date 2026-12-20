package com.kayconnect.contacts.application;

import java.util.UUID;

/**
 * Périmètre de contacts visible par l'utilisateur courant.
 *
 * @param organizationId  {@code null} : ses contacts personnels
 * @param restrictToUser  contacts d'entreprise limités à ceux qu'il a collectés
 */
public record ContactScope(UUID userId, UUID organizationId, boolean restrictToUser) {
}
