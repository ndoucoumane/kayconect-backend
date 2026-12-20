package com.kayconnect.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.common.text.SlugGenerator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SlugGeneratorTests {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Keblink Digital|keblink-digital",
        "Café Ndiaye & Fils|cafe-ndiaye-fils",
        "  --Société Générale--  |societe-generale",
        "AB|org-ab",
        "!!!|org"
    })
    void slugifiesNames(String name, String expected) {
        assertThat(SlugGenerator.slugify(name, "org")).isEqualTo(expected).matches(ValidationPatterns.SLUG);
    }

    @ParameterizedTest
    @CsvSource({"a-very-long-organization-name-that-goes-well-beyond-the-maximum-length-allowed"})
    void truncatesLongNamesWithoutTrailingDash(String name) {
        assertThat(SlugGenerator.slugify(name, "org")).hasSizeLessThanOrEqualTo(50).doesNotEndWith("-");
    }

    @ParameterizedTest
    @CsvSource({"keblink-digital"})
    void randomSuffixKeepsAValidSlug(String base) {
        assertThat(SlugGenerator.withRandomSuffix(base))
                .startsWith(base + "-")
                .hasSize(base.length() + 7)
                .matches(ValidationPatterns.SLUG);
    }
}
