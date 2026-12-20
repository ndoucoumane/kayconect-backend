package com.kayconnect.design.config;

import com.kayconnect.common.color.ColorContrast;
import com.kayconnect.common.exception.BusinessRuleException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Valide un design complet : structure, couleurs {@code #RRGGBB}, lisibilité (contraste WCAG),
 * cohérence de l'arrière-plan et présence de chaque section exactement une fois.
 */
public final class DesignValidator {

    static final double MIN_MUTED_CONTRAST = 3.0;
    private static final String HEX_COLOR = "^#[0-9A-Fa-f]{6}$";

    private DesignValidator() {
    }

    /** @return le design avec des couleurs normalisées en majuscules */
    public static DesignConfig validate(DesignConfig design) {
        List<String> problems = new ArrayList<>();
        if (design == null) {
            throw invalid(List.of("design absent"));
        }
        require(design.theme(), "theme", problems);
        require(design.layout(), "layout", problems);
        validateColors(design.colors(), problems);
        validateTypography(design.typography(), problems);
        validateBackground(design.background(), problems);
        validateButtons(design.buttons(), problems);
        validateSections(design.sections(), problems);
        if (problems.isEmpty()) {
            validateReadability(design, problems);
        }
        if (!problems.isEmpty()) {
            throw invalid(problems);
        }
        return normalize(design);
    }

    private static void validateColors(DesignConfig.Colors colors, List<String> problems) {
        if (colors == null) {
            problems.add("colors : obligatoire");
            return;
        }
        color(colors.primary(), "colors.primary", problems);
        color(colors.secondary(), "colors.secondary", problems);
        color(colors.background(), "colors.background", problems);
        color(colors.surface(), "colors.surface", problems);
        color(colors.text(), "colors.text", problems);
        color(colors.mutedText(), "colors.mutedText", problems);
    }

    private static void validateTypography(DesignConfig.Typography typography, List<String> problems) {
        if (typography == null) {
            problems.add("typography : obligatoire");
            return;
        }
        require(typography.headingFont(), "typography.headingFont", problems);
        require(typography.bodyFont(), "typography.bodyFont", problems);
        require(typography.scale(), "typography.scale", problems);
    }

    private static void validateBackground(DesignConfig.Background background, List<String> problems) {
        if (background == null || background.type() == null) {
            problems.add("background.type : obligatoire");
            return;
        }
        if (background.type() == BackgroundType.SOLID) {
            color(background.color(), "background.color", problems);
            if (background.gradientFrom() != null || background.gradientTo() != null || background.gradientAngle() != null) {
                problems.add("background : un fond uni n'a pas de dégradé");
            }
        } else {
            color(background.gradientFrom(), "background.gradientFrom", problems);
            color(background.gradientTo(), "background.gradientTo", problems);
            if (background.gradientAngle() == null || background.gradientAngle() < 0 || background.gradientAngle() > 359) {
                problems.add("background.gradientAngle : entre 0 et 359");
            }
            if (background.color() != null) {
                problems.add("background : un dégradé n'a pas de couleur unie");
            }
        }
    }

    private static void validateButtons(DesignConfig.Buttons buttons, List<String> problems) {
        if (buttons == null) {
            problems.add("buttons : obligatoire");
            return;
        }
        require(buttons.shape(), "buttons.shape", problems);
        require(buttons.style(), "buttons.style", problems);
    }

    private static void validateSections(List<DesignConfig.Section> sections, List<String> problems) {
        if (sections == null) {
            problems.add("sections : obligatoire");
            return;
        }
        Set<SectionType> seen = EnumSet.noneOf(SectionType.class);
        for (DesignConfig.Section section : sections) {
            if (section == null || section.type() == null) {
                problems.add("sections : type obligatoire");
            } else if (!seen.add(section.type())) {
                problems.add("sections : " + section.type() + " apparaît plusieurs fois");
            }
        }
        Set<SectionType> missing = EnumSet.allOf(SectionType.class);
        missing.removeAll(seen);
        if (!missing.isEmpty()) {
            problems.add("sections : manquantes " + missing);
        }
    }

    /** Le texte doit rester lisible sur le fond de page (y compris aux deux extrémités d'un dégradé) et sur les surfaces. */
    private static void validateReadability(DesignConfig design, List<String> problems) {
        DesignConfig.Colors colors = design.colors();
        List<String> pageBackgrounds = design.background().type() == BackgroundType.SOLID
                ? List.of(design.background().color())
                : List.of(design.background().gradientFrom(), design.background().gradientTo());
        for (String pageBackground : pageBackgrounds) {
            contrast(colors.text(), pageBackground, ColorContrast.MIN_TEXT_CONTRAST, "colors.text / arrière-plan", problems);
        }
        contrast(colors.text(), colors.surface(), ColorContrast.MIN_TEXT_CONTRAST, "colors.text / colors.surface", problems);
        contrast(colors.mutedText(), colors.surface(), MIN_MUTED_CONTRAST, "colors.mutedText / colors.surface", problems);
    }

    private static void contrast(String foreground, String background, double minimum, String label, List<String> problems) {
        double ratio = ColorContrast.ratio(foreground, background);
        if (ratio < minimum) {
            problems.add(String.format(Locale.ROOT, "%s : contraste %.1f:1 insuffisant (minimum %.1f:1)", label, ratio, minimum));
        }
    }

    private static void color(String value, String field, List<String> problems) {
        if (value == null || !value.matches(HEX_COLOR)) {
            problems.add(field + " : couleur #RRGGBB attendue");
        }
    }

    private static void require(Object value, String field, List<String> problems) {
        if (value == null) {
            problems.add(field + " : obligatoire");
        }
    }

    private static DesignConfig normalize(DesignConfig design) {
        DesignConfig.Colors c = design.colors();
        DesignConfig.Background b = design.background();
        return new DesignConfig(design.theme(),
                new DesignConfig.Colors(upper(c.primary()), upper(c.secondary()), upper(c.background()), upper(c.surface()),
                        upper(c.text()), upper(c.mutedText())),
                design.typography(),
                new DesignConfig.Background(b.type(), upper(b.color()), upper(b.gradientFrom()), upper(b.gradientTo()),
                        b.gradientAngle()),
                design.buttons(), design.layout(), List.copyOf(design.sections()));
    }

    private static String upper(String color) {
        return color == null ? null : ColorContrast.normalize(color);
    }

    private static BusinessRuleException invalid(List<String> problems) {
        return new BusinessRuleException("INVALID_DESIGN", "Design invalide : " + String.join(" ; ", problems) + ".");
    }
}
