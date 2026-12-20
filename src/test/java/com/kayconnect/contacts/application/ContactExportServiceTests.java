package com.kayconnect.contacts.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ContactExportServiceTests {

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "NULL", value = {
        "Awa|Awa",
        "NULL|''",
        "Diop; SARL|\"Diop; SARL\"",
        "Dit \"Le Lion\"|\"Dit \"\"Le Lion\"\"\"",
        "=HYPERLINK(\"http://evil\")|\"'=HYPERLINK(\"\"http://evil\"\")\"",
        "+221771234567|\"'+221771234567\"",
        "-2+3|\"'-2+3\"",
        "@SUM(A1)|\"'@SUM(A1)\""
    })
    void csvCellsAreQuotedAndFormulasNeutralized(String value, String expected) {
        assertThat(ContactExportService.cell(value)).isEqualTo(expected);
    }
}
