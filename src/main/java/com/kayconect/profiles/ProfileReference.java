package com.kayconect.profiles;

import java.util.UUID;

/**
 * Vue minimale d'un profil, partagée avec les autres modules (cartes, QR, page publique).
 */
public record ProfileReference(UUID id, UUID ownerUserId, UUID organizationId, String slug, boolean active) {
}
