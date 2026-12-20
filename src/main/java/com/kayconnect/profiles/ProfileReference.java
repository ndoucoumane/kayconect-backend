package com.kayconnect.profiles;

import java.util.UUID;

/**
 * Vue minimale d'un profil, partagée avec les autres modules (cartes, QR, page publique).
 *
 * @param ownerUserId propriétaire individuel, ou {@code null} pour un profil d'entreprise
 */
public record ProfileReference(UUID id, UUID ownerUserId, UUID organizationId, String slug, boolean active) {

    public boolean organizationOwned() {
        return ownerUserId == null;
    }
}
