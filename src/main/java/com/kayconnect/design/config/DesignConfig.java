package com.kayconnect.design.config;

import java.util.List;

/**
 * Design complet d'une carte (schéma {@value #SCHEMA_VERSION}). Toutes les valeurs proviennent de
 * listes fermées ou sont des couleurs {@code #RRGGBB} : aucune valeur libre (CSS, URL, script).
 */
public record DesignConfig(
        Theme theme,
        Colors colors,
        Typography typography,
        Background background,
        Buttons buttons,
        Layout layout,
        List<Section> sections) {

    public static final int SCHEMA_VERSION = 1;

    public record Colors(String primary, String secondary, String background, String surface, String text,
            String mutedText) {
    }

    public record Typography(FontFamily headingFont, FontFamily bodyFont, FontScale scale) {
    }

    /**
     * @param color couleur unie ({@code SOLID})
     * @param gradientFrom couleur de départ ({@code GRADIENT})
     * @param gradientTo couleur d'arrivée ({@code GRADIENT})
     * @param gradientAngle angle en degrés, 0 à 359 ({@code GRADIENT})
     */
    public record Background(BackgroundType type, String color, String gradientFrom, String gradientTo,
            Integer gradientAngle) {
    }

    public record Buttons(ButtonShape shape, ButtonStyle style) {
    }

    public record Section(SectionType type, boolean visible) {
    }
}
