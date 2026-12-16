package com.kayconect.nfc.web;

import com.kayconect.nfc.application.IssuedSession;
import com.kayconect.nfc.domain.ChipModel;
import com.kayconect.nfc.domain.NdefUriMessage;
import com.kayconect.nfc.domain.NfcAssociationSession;
import com.kayconect.nfc.domain.SessionPurpose;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public record SessionResponse(
        UUID id,
        @Schema(description = "Jeton à usage unique, communiqué une seule fois, à renvoyer à la confirmation")
        String token,
        SessionPurpose purpose,
        UUID digitalCardId,
        UUID physicalCardId,
        UUID chipId,
        @Schema(description = "URL à écrire (enregistrement NDEF URI)", example = "https://kayconect.com/p/AbC123xYz789?src=nfc")
        String ndefUrl,
        @Schema(description = "Bloc TLV NDEF prêt à écrire (hexadécimal), à partir de la page 4 d'une NTAG21x")
        String ndefMessageHex,
        @Schema(description = "Modèles de puces compatibles (capacité suffisante)") List<CompatibleModel> compatibleModels,
        Instant expiresAt) {

    @Schema(name = "NfcCompatibleModel")
    public record CompatibleModel(ChipModel model, String manufacturer, int ndefCapacity) {
    }

    static SessionResponse from(IssuedSession issued) {
        NfcAssociationSession session = issued.session();
        byte[] tlv = NdefUriMessage.tlv(session.getNdefUrl());
        return new SessionResponse(session.getId(), issued.token(), session.getPurpose(), session.getDigitalCardId(),
                session.getPhysicalCardId(), session.getChipId(), session.getNdefUrl(), issued.ndefMessageHex(),
                Arrays.stream(ChipModel.values()).filter(model -> model.fits(tlv))
                        .map(model -> new CompatibleModel(model, model.manufacturer(), model.ndefCapacity())).toList(),
                session.getExpiresAt());
    }
}
