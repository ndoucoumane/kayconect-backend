package com.kayconnect.design;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.design.config.BackgroundType;
import com.kayconnect.design.config.DesignConfig;
import com.kayconnect.design.config.DesignOverrides;
import com.kayconnect.design.config.DesignValidator;
import com.kayconnect.design.config.FontFamily;
import com.kayconnect.design.config.Layout;
import com.kayconnect.design.config.SectionType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DesignValidatorTests {

    @Test
    void acceptsAndNormalizesAValidDesign() {
        DesignConfig validated = DesignValidator.validate(DesignFixtures.light());

        assertThat(validated.colors().primary()).isEqualTo("#0A66C2");
        assertThat(validated.sections()).hasSize(SectionType.values().length);
    }

    @Test
    void rejectsUnreadableTextColors() {
        DesignConfig base = DesignFixtures.light();
        DesignConfig lowContrast = new DesignOverrides(null,
                new DesignOverrides.ColorOverrides(null, null, null, null, "#C0C4CC", null),
                null, null, null, null, null).applyTo(base);

        assertThatThrownBy(() -> DesignValidator.validate(lowContrast))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_DESIGN")
                .hasMessageContaining("colors.text / arrière-plan")
                .hasMessageContaining("colors.text / colors.surface");
    }

    @Test
    void textMustBeReadableAtBothEndsOfAGradient() {
        DesignConfig gradient = new DesignOverrides(null, null, null,
                new DesignConfig.Background(BackgroundType.GRADIENT, null, "#FFFFFF", "#1F2933", 90),
                null, null, null).applyTo(DesignFixtures.light());

        assertThatThrownBy(() -> DesignValidator.validate(gradient)).hasMessageContaining("colors.text / arrière-plan");
    }

    @Test
    void backgroundMustBeConsistent() {
        assertProblem(new DesignConfig.Background(BackgroundType.SOLID, "#FFFFFF", "#000000", null, null),
                "un fond uni n'a pas de dégradé");
        assertProblem(new DesignConfig.Background(BackgroundType.GRADIENT, null, "#FFFFFF", "#F5F7FA", 400),
                "gradientAngle");
        assertProblem(new DesignConfig.Background(BackgroundType.GRADIENT, "#FFFFFF", "#FFFFFF", "#F5F7FA", 10),
                "un dégradé n'a pas de couleur unie");
        assertProblem(new DesignConfig.Background(BackgroundType.SOLID, "blue", null, null, null), "background.color");
    }

    @Test
    void everySectionMustAppearExactlyOnce() {
        List<DesignConfig.Section> duplicated = new ArrayList<>(DesignFixtures.allSections());
        duplicated.set(1, new DesignConfig.Section(SectionType.CONTACT_ACTIONS, false));
        DesignConfig design = new DesignOverrides(null, null, null, null, null, null, duplicated)
                .applyTo(DesignFixtures.light());

        assertThatThrownBy(() -> DesignValidator.validate(design))
                .hasMessageContaining("CONTACT_ACTIONS apparaît plusieurs fois")
                .hasMessageContaining("manquantes [BIO]");
    }

    @Test
    void rejectsMissingOrMalformedValues() {
        DesignConfig broken = new DesignConfig(null,
                new DesignConfig.Colors("#FFF", "red", "#F5F7FA", "#FFFFFF", "#1F2933", "url(javascript:x)"),
                new DesignConfig.Typography(null, FontFamily.INTER, null),
                null, null, Layout.CLASSIC, null);

        assertThatThrownBy(() -> DesignValidator.validate(broken))
                .hasMessageContaining("theme : obligatoire")
                .hasMessageContaining("colors.primary")
                .hasMessageContaining("colors.mutedText")
                .hasMessageContaining("typography.headingFont")
                .hasMessageContaining("background.type")
                .hasMessageContaining("buttons : obligatoire")
                .hasMessageContaining("sections : obligatoire");
    }

    @Test
    void overridesMergeColorsFieldByFieldAndReplaceBlocks() {
        DesignConfig base = DesignFixtures.light();
        DesignOverrides overrides = new DesignOverrides(null,
                new DesignOverrides.ColorOverrides("#7C3AED", null, null, null, null, null),
                new DesignOverrides.TypographyOverrides(FontFamily.PLAYFAIR_DISPLAY, null, null),
                null, null, Layout.BANNER, null);

        DesignConfig merged = overrides.applyTo(base);

        assertThat(merged.colors().primary()).isEqualTo("#7C3AED");
        assertThat(merged.colors().text()).isEqualTo(base.colors().text());
        assertThat(merged.typography().headingFont()).isEqualTo(FontFamily.PLAYFAIR_DISPLAY);
        assertThat(merged.typography().bodyFont()).isEqualTo(base.typography().bodyFont());
        assertThat(merged.layout()).isEqualTo(Layout.BANNER);
        assertThat(merged.background()).isEqualTo(base.background());
        assertThat(DesignOverrides.NONE.applyTo(base)).isEqualTo(base);
    }

    private static void assertProblem(DesignConfig.Background background, String expected) {
        DesignConfig design = new DesignOverrides(null, null, null, background, null, null, null)
                .applyTo(DesignFixtures.light());
        assertThatThrownBy(() -> DesignValidator.validate(design)).hasMessageContaining(expected);
    }
}
