package com.kayconnect.nfc.domain;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/**
 * Message NDEF d'un seul enregistrement URI (NFC Forum, type « U »), enveloppé dans un bloc TLV prêt à
 * écrire sur une puce Type 2 (NTAG21x). Le préfixe {@code https://} ou {@code http://} est abrégé.
 */
public final class NdefUriMessage {

    private static final String[] PREFIXES = {"", "http://www.", "https://www.", "http://", "https://"};

    private NdefUriMessage() {
    }

    /** Bloc TLV complet : {@code 03 <longueur> <message> FE}. */
    public static byte[] tlv(String url) {
        byte[] message = message(url);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x03);
        if (message.length < 0xFF) {
            out.write(message.length);
        } else {
            out.write(0xFF);
            out.write(message.length >> 8);
            out.write(message.length & 0xFF);
        }
        out.writeBytes(message);
        out.write(0xFE);
        return out.toByteArray();
    }

    public static String tlvHex(String url) {
        return HexFormat.of().withUpperCase().formatHex(tlv(url));
    }

    /** Enregistrement unique (MB, ME), bien connu (TNF 1), de type « U ». */
    static byte[] message(String url) {
        int code = 0;
        for (int i = PREFIXES.length - 1; i > 0; i--) {
            if (url.startsWith(PREFIXES[i]) && PREFIXES[i].length() > PREFIXES[code].length()) {
                code = i;
            }
        }
        byte[] rest = url.substring(PREFIXES[code].length()).getBytes(StandardCharsets.UTF_8);
        int payloadLength = 1 + rest.length;
        boolean shortRecord = payloadLength <= 0xFF;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x80 | 0x40 | (shortRecord ? 0x10 : 0) | 0x01);
        out.write(1);
        if (shortRecord) {
            out.write(payloadLength);
        } else {
            out.write(payloadLength >>> 24);
            out.write((payloadLength >>> 16) & 0xFF);
            out.write((payloadLength >>> 8) & 0xFF);
            out.write(payloadLength & 0xFF);
        }
        out.write('U');
        out.write(code);
        out.writeBytes(rest);
        return out.toByteArray();
    }
}
