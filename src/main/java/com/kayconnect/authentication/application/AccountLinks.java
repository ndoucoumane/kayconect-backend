package com.kayconnect.authentication.application;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Liens du frontend inclus dans les emails.
 */
@Component
public class AccountLinks {

    private final String frontendBaseUrl;

    AccountLinks(@Value("${kayconnect.frontend.base-url}") String frontendBaseUrl) {
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    public String emailVerification(String token) {
        return frontendBaseUrl + "/verify-email?token=" + encode(token);
    }

    public String passwordReset(String token) {
        return frontendBaseUrl + "/reset-password?token=" + encode(token);
    }

    public String login() {
        return frontendBaseUrl + "/login";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
