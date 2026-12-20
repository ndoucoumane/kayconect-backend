package com.kayconnect.sharing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.sharing.domain.QrColors;
import com.kayconnect.sharing.domain.ScanSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SharingDomainTests {

    @Test
    void readableColorsAreAccepted() {
        assertThatCode(() -> QrColors.requireReadable("#000000", "#FFFFFF")).doesNotThrowAnyException();
        assertThatCode(() -> QrColors.requireReadable("#0A2540", "#F5F7FA")).doesNotThrowAnyException();
        assertThat(QrColors.contrastRatio("#000000", "#FFFFFF")).isEqualTo(21.0);
    }

    @Test
    void invertedOrLowContrastColorsAreRejected() {
        assertThatThrownBy(() -> QrColors.requireReadable("#FFFFFF", "#000000"))
                .extracting("code").isEqualTo("QR_COLORS_INVERTED");
        assertThatThrownBy(() -> QrColors.requireReadable("#777777", "#999999"))
                .extracting("code").isEqualTo("QR_CONTRAST_TOO_LOW");
        assertThatThrownBy(() -> QrColors.requireReadable("#123456", "#123456"))
                .extracting("code").isEqualTo("QR_COLORS_INVERTED");
    }

    @ParameterizedTest
    @CsvSource(nullValues = "NULL", value = {
        "qr,QR", "QR,QR", "nfc,NFC", "NULL,LINK", "email,LINK", "'',LINK"
    })
    void sourceIsReadFromTheUrlParameter(String parameter, ScanSource expected) {
        assertThat(ScanSource.fromParameter(parameter)).isEqualTo(expected);
    }
}
