package com.kayconnect.common.color;

import java.util.Locale;

/**
 * Calculs de contraste WCAG 2.x entre couleurs hexadécimales {@code #RRGGBB}.
 */
public final class ColorContrast {

    /** Contraste minimal WCAG AA pour un texte courant. */
    public static final double MIN_TEXT_CONTRAST = 4.5;

    private ColorContrast() {
    }

    public static double ratio(String first, String second) {
        double lighter = Math.max(luminance(first), luminance(second));
        double darker = Math.min(luminance(first), luminance(second));
        return (lighter + 0.05) / (darker + 0.05);
    }

    /** Luminance relative WCAG 2.x. */
    public static double luminance(String hexColor) {
        int rgb = toRgb(hexColor);
        return 0.2126 * channel((rgb >> 16) & 0xFF) + 0.7152 * channel((rgb >> 8) & 0xFF) + 0.0722 * channel(rgb & 0xFF);
    }

    public static int toRgb(String hexColor) {
        return Integer.parseInt(hexColor.substring(1), 16);
    }

    public static String normalize(String hexColor) {
        return hexColor.toUpperCase(Locale.ROOT);
    }

    private static double channel(int value) {
        double normalized = value / 255.0;
        return normalized <= 0.03928 ? normalized / 12.92 : Math.pow((normalized + 0.055) / 1.055, 2.4);
    }
}
