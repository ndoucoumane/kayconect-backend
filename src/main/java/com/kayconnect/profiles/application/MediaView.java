package com.kayconnect.profiles.application;

import com.kayconnect.profiles.domain.Visibility;
import java.time.Instant;
import java.util.UUID;

/**
 * Fichier d'un profil avec son URL de lecture temporaire.
 */
public record MediaView(
        UUID id,
        String title,
        String originalFilename,
        String contentType,
        long sizeBytes,
        Visibility visibility,
        String url,
        Instant createdAt) {
}
