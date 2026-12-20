package com.kayconnect.sharing.web;

import com.kayconnect.sharing.application.QrCodeView;
import com.kayconnect.sharing.domain.ErrorCorrection;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record QrCodeResponse(
        UUID cardId,
        @Schema(description = "Contenu encodé : URL permanente de la carte, jamais de coordonnées")
        String encodedUrl,
        ErrorCorrection errorCorrection,
        int margin,
        String foregroundColor,
        String backgroundColor,
        @Schema(description = "Incrémentée à chaque régénération du rendu") int renderVersion,
        Instant regeneratedAt,
        String pngUrl,
        String svgUrl) {

    static QrCodeResponse from(QrCodeView view) {
        String base = "/api/v1/cards/" + view.cardId() + "/qr-code";
        return new QrCodeResponse(view.cardId(), view.encodedUrl(), view.options().errorCorrection(),
                view.options().margin(), view.options().foregroundColor(), view.options().backgroundColor(),
                view.renderVersion(), view.regeneratedAt(), base + ".png", base + ".svg");
    }
}
