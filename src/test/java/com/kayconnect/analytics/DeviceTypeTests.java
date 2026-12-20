package com.kayconnect.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.analytics.domain.DeviceType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DeviceTypeTests {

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
