package com.kayconect.profiles.web;

import com.kayconect.profiles.application.MediaView;
import com.kayconect.profiles.domain.Visibility;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record MediaResponse(
        UUID id,
        String title,
        String filename,
        String contentType,
        long sizeBytes,
        Visibility visibility,
        @Schema(description = "URL de lecture temporaire (pré-signée)") String url,
        Instant createdAt) {

    static MediaResponse from(MediaView view) {
        return view == null ? null : new MediaResponse(view.id(), view.title(), view.originalFilename(),
                view.contentType(), view.sizeBytes(), view.visibility(), view.url(), view.createdAt());
    }
}
