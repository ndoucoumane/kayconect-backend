package com.kayconnect.nfc.web;

import com.kayconnect.nfc.application.NfcChipService;
import com.kayconnect.nfc.domain.SessionPurpose;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SessionRequest(
        @Schema(description = "ASSOCIATE : nouvelle puce ; REASSOCIATE : puce autonome vers une autre carte ; "
                + "REPLACE : nouvelle puce reprenant l'association d'une autre") @NotNull SessionPurpose purpose,
        @Schema(description = "ASSOCIATE (puce autonome) ou REASSOCIATE : carte numérique visée") UUID digitalCardId,
        @Schema(description = "ASSOCIATE : carte physique NFC dont la puce est écrite") UUID physicalCardId,
        @Schema(description = "REASSOCIATE ou REPLACE : puce concernée") UUID chipId) {

    NfcChipService.SessionCommand toCommand() {
        return new NfcChipService.SessionCommand(purpose, digitalCardId, physicalCardId, chipId);
    }
}
