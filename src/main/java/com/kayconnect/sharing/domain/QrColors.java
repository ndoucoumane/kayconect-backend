package com.kayconnect.sharing.domain;

import com.kayconnect.common.color.ColorContrast;
import com.kayconnect.common.exception.BusinessRuleException;

/**
 * Règles de couleur d'un QR Code lisible par tous les lecteurs : modules foncés sur fond clair, avec
 * un rapport de contraste WCAG d'au moins {@value #MIN_CONTRAST_RATIO}:1.
 */
public final class QrColors {

    public static final double MIN_CONTRAST_RATIO = ColorContrast.MIN_TEXT_CONTRAST;

    private QrColors() {
    }

    public static void requireReadable(String foreground, String background) {
        if (ColorContrast.luminance(foreground) >= ColorContrast.luminance(background)) {
            throw new BusinessRuleException("QR_COLORS_INVERTED",
                    "Le QR Code doit être plus foncé que son fond pour rester lisible.");
        }
        if (contrastRatio(foreground, background) < MIN_CONTRAST_RATIO) {
            throw new BusinessRuleException("QR_CONTRAST_TOO_LOW",
                    "Le contraste entre le QR Code et son fond est insuffisant pour être scanné.");
        }
    }

    public static double contrastRatio(String first, String second) {
        return ColorContrast.ratio(first, second);
    }

    public static String normalize(String hexColor) {
        return ColorContrast.normalize(hexColor);
    }

    public static int toRgb(String hexColor) {
        return ColorContrast.toRgb(hexColor);
    }
}
