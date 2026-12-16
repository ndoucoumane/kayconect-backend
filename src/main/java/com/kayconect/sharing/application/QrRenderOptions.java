package com.kayconect.sharing.application;

import com.kayconect.sharing.domain.CardQrCode;
import com.kayconect.sharing.domain.ErrorCorrection;

/**
 * Réglages de rendu d'un QR Code.
 */
public record QrRenderOptions(ErrorCorrection errorCorrection, int margin, String foregroundColor,
        String backgroundColor) {

    static QrRenderOptions of(CardQrCode qrCode) {
        return new QrRenderOptions(qrCode.getErrorCorrection(), qrCode.getMargin(), qrCode.getForegroundColor(),
                qrCode.getBackgroundColor());
    }
}
