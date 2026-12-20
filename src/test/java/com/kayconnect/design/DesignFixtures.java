package com.kayconnect.design;

import com.kayconnect.design.config.BackgroundType;
import com.kayconnect.design.config.ButtonShape;
import com.kayconnect.design.config.ButtonStyle;
import com.kayconnect.design.config.DesignConfig;
import com.kayconnect.design.config.FontFamily;
import com.kayconnect.design.config.FontScale;
import com.kayconnect.design.config.Layout;
import com.kayconnect.design.config.SectionType;
import com.kayconnect.design.config.Theme;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Configurations de design valides pour les tests (objets Java et équivalents JSON).
 */
public final class DesignFixtures {

    private DesignFixtures() {
    }

    public static DesignConfig light() {
        return new DesignConfig(Theme.LIGHT,
                new DesignConfig.Colors("#0a66c2", "#00A19A", "#F5F7FA", "#FFFFFF", "#1F2933", "#52606D"),
                new DesignConfig.Typography(FontFamily.POPPINS, FontFamily.INTER, FontScale.MEDIUM),
                new DesignConfig.Background(BackgroundType.SOLID, "#F5F7FA", null, null, null),
                new DesignConfig.Buttons(ButtonShape.ROUNDED, ButtonStyle.FILLED),
                Layout.CLASSIC,
                allSections());
    }

    public static List<DesignConfig.Section> allSections() {
        return Arrays.stream(SectionType.values()).map(type -> new DesignConfig.Section(type, true)).toList();
    }

    public static Map<String, Object> lightJson() {
        return Map.of(
                "theme", "LIGHT",
                "colors", Map.of("primary", "#0A66C2", "secondary", "#00A19A", "background", "#F5F7FA",
                        "surface", "#FFFFFF", "text", "#1F2933", "mutedText", "#52606D"),
                "typography", Map.of("headingFont", "POPPINS", "bodyFont", "INTER", "scale", "MEDIUM"),
                "background", Map.of("type", "SOLID", "color", "#F5F7FA"),
                "buttons", Map.of("shape", "ROUNDED", "style", "FILLED"),
                "layout", "CLASSIC",
                "sections", Arrays.stream(SectionType.values()).map(type -> Map.of("type", type.name(), "visible", true)).toList());
    }
}
