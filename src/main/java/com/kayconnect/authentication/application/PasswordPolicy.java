package com.kayconnect.authentication.application;

import com.kayconnect.common.exception.BusinessRuleException;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Politique de mot de passe inspirée de NIST SP 800-63B : longueur de 10 à 128 caractères (contrôlée
 * par la validation des requêtes), aucune règle de composition, mais refus des mots de passe triviaux
 * (liés à l'email, répétitifs ou très courants).
 */
@Component
public class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 128;

    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "1234567890", "12345678910", "0123456789", "123456789a", "azertyuiop", "qwertyuiop",
            "motdepasse", "motdepasse1", "motdepasse123", "password12", "password123", "password1234",
            "passw0rd123", "iloveyou12", "abcdefghij", "1q2w3e4r5t", "qwerty1234", "azerty1234",
            "senegal2024", "senegal2025", "senegal2026", "kayconnect", "kayconnect123", "kayconect",
            "kayconect123", "bienvenue1", "bienvenue123", "welcome123", "admin12345", "changeme123");

    public void check(String password, String email) {
        String lower = password.toLowerCase(Locale.ROOT);
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        String localPart = normalizedEmail.contains("@")
                ? normalizedEmail.substring(0, normalizedEmail.indexOf('@'))
                : normalizedEmail;

        if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw weak("Le mot de passe doit contenir entre " + MIN_LENGTH + " et " + MAX_LENGTH + " caractères.");
        }
        if (lower.equals(normalizedEmail) || (localPart.length() >= 4 && lower.contains(localPart))) {
            throw weak("Le mot de passe ne doit pas reprendre votre adresse email.");
        }
        if (lower.chars().distinct().count() <= 2) {
            throw weak("Le mot de passe est trop répétitif.");
        }
        if (COMMON_PASSWORDS.contains(lower)) {
            throw weak("Ce mot de passe est trop courant.");
        }
    }

    private static BusinessRuleException weak(String message) {
        return new BusinessRuleException("WEAK_PASSWORD", message);
    }
}
