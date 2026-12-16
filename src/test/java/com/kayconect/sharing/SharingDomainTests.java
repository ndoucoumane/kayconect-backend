package com.kayconect.sharing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconect.sharing.domain.DeviceType;
import com.kayconect.sharing.domain.QrColors;
import com.kayconect.sharing.domain.ScanSource;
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

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "NULL", value = {
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148|MOBILE",
        "Mozilla/5.0 (Linux; Android 14; SM-A546B) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36|MOBILE",
        "Mozilla/5.0 (iPad; CPU OS 17_0 like Mac OS X) AppleWebKit/605.1.15|TABLET",
        "Mozilla/5.0 (Linux; Android 13; SM-X200) AppleWebKit/537.36 Chrome/120 Safari/537.36|TABLET",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120 Safari/537.36|DESKTOP",
        "WhatsApp/2.23.20.0 A|BOT",
        "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)|BOT",
        "Googlebot/2.1 (+http://www.google.com/bot.html)|BOT",
        "curl/8.5.0|BOT",
        "NULL|UNKNOWN",
        "SomethingElse/1.0|UNKNOWN"
    })
    void deviceTypeIsInferredFromTheUserAgent(String userAgent, DeviceType expected) {
        assertThat(DeviceType.fromUserAgent(userAgent)).isEqualTo(expected);
    }
}
