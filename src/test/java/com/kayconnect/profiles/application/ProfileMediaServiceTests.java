package com.kayconnect.profiles.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ProfileMediaServiceTests {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "CV Awa Diop.pdf|CV_Awa_Diop.pdf",
        "../../etc/passwd|passwd.pdf",
        "C:\\Users\\awa\\brochure.PDF|brochure.PDF",
        "rapport\";x=\"y.pdf|rapport_x_y.pdf",
        "présentation été.pdf|pr_sentation_t_.pdf",
        "|document.pdf",
        ".hidden.pdf|hidden.pdf"
    })
    void sanitizesFilenamesForContentDisposition(String original, String expected) {
        assertThat(ProfileMediaService.sanitizeFilename(original)).isEqualTo(expected).matches("^[A-Za-z0-9._-]+$");
    }
}
