package com.kayconnect.design.config;

import java.util.List;

/**
 * Personnalisation partielle d'une carte, appliquée par-dessus le modèle. Une valeur absente
 * conserve celle du modèle ; {@code colors} et {@code typography} se fusionnent champ par champ,
 * {@code background}, {@code buttons} et {@code sections} se remplacent en bloc.
 */
public record DesignOverrides(
        Theme theme,
        ColorOverrides colors,
        TypographyOverrides typography,
        DesignConfig.Background background,
        DesignConfig.Buttons buttons,
        Layout layout,
        List<DesignConfig.Section> sections) {

    public static final DesignOverrides NONE = new DesignOverrides(null, null, null, null, null, null, null);

    public record ColorOverrides(String primary, String secondary, String background, String surface, String text,
            String mutedText) {
    }

    public record TypographyOverrides(FontFamily headingFont, FontFamily bodyFont, FontScale scale) {
    }

    public DesignConfig applyTo(DesignConfig base) {
        DesignConfig.Colors baseColors = base.colors();
        DesignConfig.Colors mergedColors = colors == null ? baseColors : new DesignConfig.Colors(
                pick(colors.primary(), baseColors.primary()),
                pick(colors.secondary(), baseColors.secondary()),
                pick(colors.background(), baseColors.background()),
                pick(colors.surface(), baseColors.surface()),
                pick(colors.text(), baseColors.text()),
                pick(colors.mutedText(), baseColors.mutedText()));
        DesignConfig.Typography baseTypography = base.typography();
        DesignConfig.Typography mergedTypography = typography == null ? baseTypography : new DesignConfig.Typography(
                pick(typography.headingFont(), baseTypography.headingFont()),
                pick(typography.bodyFont(), baseTypography.bodyFont()),
                pick(typography.scale(), baseTypography.scale()));
        return new DesignConfig(
                pick(theme, base.theme()),
                mergedColors,
                mergedTypography,
                pick(background, base.background()),
                pick(buttons, base.buttons()),
                pick(layout, base.layout()),
                pick(sections, base.sections()));
    }

    private static <T> T pick(T override, T base) {
        return override == null ? base : override;
    }
}
