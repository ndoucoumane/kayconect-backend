package com.kayconnect.audit.web;

import com.fasterxml.jackson.annotation.JsonRawValue;
import com.kayconnect.audit.domain.AuditEvent;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(
        @Schema(description = "Rang dans la chaîne") long sequence,
        UUID id,
        Instant occurredAt,
        @Schema(description = "Auteur ; absent pour une action du système ou d'un prestataire") UUID actorId,
        @Schema(example = "USER_SUSPENDED") String action,
        @Schema(example = "USER") String targetType,
        String targetId,
        UUID organizationId,
        @Schema(description = "Détails (objet JSON)", type = "object") @JsonRawValue String details,
        String previousHash,
        String hash) {

    static AuditEventResponse from(AuditEvent event) {
        return new AuditEventResponse(event.getSequence(), event.getId(), event.getOccurredAt(), event.getActorId(),
                event.getAction(), event.getTargetType(), event.getTargetId(), event.getOrganizationId(),
                event.getDetails(), event.getPreviousHash(), event.getHash());
    }
}
