package com.kayconnect.analytics.application;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Empreinte pseudonyme d'un visiteur : HMAC-SHA256(secret, jour + IP). L'IP n'est jamais stockée et
 * l'empreinte change chaque jour : elle permet de compter les visiteurs uniques et d'écarter les
 * doublons, sans permettre de suivre une personne dans le temps.
 */
@Component
public class VisitorFingerprint {

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    VisitorFingerprint(AnalyticsProperties properties) {
        this.key = new SecretKeySpec(properties.visitorHashSecret().getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    public String of(String ipAddress, LocalDate day) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            byte[] digest = mac.doFinal((day + "|" + (ipAddress == null ? "" : ipAddress)).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("HMAC unavailable", ex);
        }
    }
}
