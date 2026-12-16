package com.kayconect.sharing.domain;

import com.kayconect.common.exception.BusinessRuleException;
import java.util.Locale;

/**
 * Règles de couleur d'un QR Code lisible par tous les lecteurs : modules foncés sur fond clair, avec
 * un rapport de contraste WCAG d'au moins {@value #MIN_CONTRAST_RATIO}:1.
 */
public final class QrColors {

    public static final double MIN_CONTRAST_RATIO = 4.5;

    private QrColors() {
    }

    public static void requireReadable(String foreground, String background) {
        double foregroundLuminance = luminance(foreground);
        double backgroundLuminance = luminance(background);
        if (foregroundLuminance >= backgroundLuminance) {
            throw new BusinessRuleException("QR_COLORS_INVERTED",
                    "Le QR Code doit être plus foncé que son fond pour rester lisible.");
        }
        if (contrastRatio(foreground, background) < MIN_CONTRAST_RATIO) {
            throw new BusinessRuleException("QR_CONTRAST_TOO_LOW",
                    "Le contraste entre le QR Code et son fond est insuffisant pour être scanné.");
        }
    }

    public static double contrastRatio(String first, String second) {
        double lighter = Math.max(luminance(first), luminance(second));
        double darker = Math.min(luminance(first), luminance(second));
        return (lighter + 0.05) / (darker + 0.05);
    }

    public static String normalize(String hexColor) {
        return hexColor.toUpperCase(Locale.ROOT);
    }

    public static int toRgb(String hexColor) {
        return Integer.parseInt(hexColor.substring(1), 16);
    }

    /** Luminance relative WCAG 2.x. */
    static double luminance(String hexColor) {
        int rgb = toRgb(hexColor);
        return 0.2126 * channel((rgb >> 16) & 0xFF) + 0.7152 * channel((rgb >> 8) & 0xFF) + 0.0722 * channel(rgb & 0xFF);
    }

    private static double channel(int value) {
        double normalized = value / 255.0;
        return normalized <= 0.03928 ? normalized / 12.92 : Math.pow((normalized + 0.055) / 1.055, 2.4);
    }
}
