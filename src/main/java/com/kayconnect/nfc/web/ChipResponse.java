package com.kayconnect.nfc.web;

import com.kayconnect.nfc.application.ChipDetails;
import com.kayconnect.nfc.domain.ChipEventType;
import com.kayconnect.nfc.domain.ChipModel;
import com.kayconnect.nfc.domain.ChipStatus;
import com.kayconnect.nfc.domain.NfcChip;
import com.kayconnect.nfc.domain.NfcChipEvent;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ChipResponse(
        UUID id,
        @Schema(description = "UID de la puce (identification, jamais authentification)") String uid,
        ChipModel model,
        String manufacturer,
        ChipStatus status,
        @Schema(description = "Organisation propriétaire ; absent pour une puce personnelle") UUID organizationId,
        UUID digitalCardId,
        @Schema(description = "Carte physique intégrant la puce ; absent pour une puce autonome") UUID physicalCardId,
        @Schema(description = "URL écrite sur la puce") String ndefUrl,
        Instant associatedAt,
        Instant deactivatedAt,
        @Schema(description = "Puce de remplacement") UUID replacedBy,
        @Schema(description = "Historique (détail uniquement)") List<Event> history) {

    @Schema(name = "NfcChipEvent")
    public record Event(ChipEventType type, UUID digitalCardId, UUID physicalCardId, String ndefUrl,
            @Schema(description = "Puce remplacée ou de remplacement") UUID relatedChipId, String note, UUID actorId,
            Instant occurredAt) {

        static Event from(NfcChipEvent event) {
            return new Event(event.getType(), event.getDigitalCardId(), event.getPhysicalCardId(), event.getNdefUrl(),
                    event.getRelatedChipId(), event.getNote(), event.getActorId(), event.getOccurredAt());
        }
    }

    static ChipResponse summary(NfcChip chip) {
        return of(chip, null);
    }

    static ChipResponse detail(ChipDetails details) {
        return of(details.chip(), details.history().stream().map(Event::from).toList());
    }

    private static ChipResponse of(NfcChip chip, List<Event> history) {
        return new ChipResponse(chip.getId(), chip.getUid(), chip.getModel(), chip.getModel().manufacturer(),
                chip.getStatus(), chip.getOrganizationId(), chip.getDigitalCardId(), chip.getPhysicalCardId(),
                chip.getNdefUrl(), chip.getAssociatedAt(), chip.getDeactivatedAt(), chip.getReplacedBy(), history);
    }
}
