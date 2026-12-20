package com.kayconnect.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FileTypeDetectorTests {

    @Test
    void detectsSupportedTypesFromTheirSignature() {
        assertThat(FileTypeDetector.detect(bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00))).contains(FileType.JPEG);
        assertThat(FileTypeDetector.detect(bytes(0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0x00))).contains(FileType.PNG);
        assertThat(FileTypeDetector.detect("RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1)))
                .contains(FileType.WEBP);
        assertThat(FileTypeDetector.detect("%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII))).contains(FileType.PDF);
    }

    @Test
    void rejectsUnknownTruncatedOrDisguisedContent() {
        assertThat(FileTypeDetector.detect(null)).isEmpty();
        assertThat(FileTypeDetector.detect(new byte[0])).isEmpty();
        assertThat(FileTypeDetector.detect(bytes(0xFF, 0xD8))).isEmpty();
        assertThat(FileTypeDetector.detect("RIFF\0\0\0\0WAVEfmt ".getBytes(StandardCharsets.ISO_8859_1))).isEmpty();
        assertThat(FileTypeDetector.detect("<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(FileTypeDetector.detect("MZ\u0090\0executable".getBytes(StandardCharsets.ISO_8859_1))).isEmpty();
    }

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }
}
