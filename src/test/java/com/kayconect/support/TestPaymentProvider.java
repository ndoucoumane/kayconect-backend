package com.kayconect.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kayconect.common.exception.UnauthorizedException;
import com.kayconect.subscriptions.application.PaymentProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Prestataire en ligne simulé : notifications JSON signées par HMAC-SHA256 du corps, comme le font
 * les agrégateurs de paiement réels.
 */
public class TestPaymentProvider implements PaymentProvider {

    public static final String NAME = "TESTPAY";
    public static final String SIGNATURE_HEADER = "X-Testpay-Signature";
    private static final byte[] SECRET = "test-only-payment-webhook-secret".getBytes(StandardCharsets.UTF_8);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public PaymentInstructions initiate(PaymentRequest request) {
        return new PaymentInstructions("Payez " + request.amount() + " " + request.currency()
                + " sur https://pay.testpay.example/" + request.reference());
    }

    @Override
    public Optional<PaymentNotification> verifyNotification(Map<String, String> headers, byte[] body) {
        String signature = headers.get(SIGNATURE_HEADER);
        if (signature == null || !MessageDigest.isEqual(sign(body).getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("PAYMENT_NOTIFICATION_INVALID", "Signature de notification invalide.");
        }
        try {
            JsonNode json = objectMapper.readTree(body);
            return Optional.of(new PaymentNotification(json.get("eventId").asText(), json.get("reference").asText(),
                    Outcome.valueOf(json.get("outcome").asText()), json.get("amount").asLong(),
                    json.get("currency").asText(), json.path("transactionId").asText(null)));
        } catch (IOException ex) {
            throw new UnauthorizedException("PAYMENT_NOTIFICATION_INVALID", "Notification illisible.");
        }
    }

    public static String sign(byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
