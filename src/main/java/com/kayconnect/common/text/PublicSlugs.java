package com.kayconnect.common.text;

import com.kayconnect.common.validation.ValidationPatterns;
import java.util.Optional;
import java.util.Set;

/**
 * Règles des identifiants publics lisibles (slug de profil, alias de carte) : format URL,
 * longueur, mots réservés aux routes de la plateforme.
 */
public final class PublicSlugs {

    public static final int MIN_LENGTH = 3;
    public static final int MAX_LENGTH = 63;

    private static final Set<String> RESERVED = Set.of(
            "admin", "api", "app", "assets", "auth", "c", "card", "cards", "contact", "dashboard", "docs",
            "help", "kayconect", "kayconnect", "login", "logout", "me", "nfc", "org", "organization",
            "organizations", "p", "platform", "pricing", "privacy", "profile", "profiles", "qr", "register",
            "settings", "signup", "static", "support", "terms", "u", "user", "users", "www");

    public enum Problem {
        INVALID_FORMAT,
        RESERVED
    }

    private PublicSlugs() {
    }

    public static Optional<Problem> check(String slug) {
        if (slug == null || slug.length() < MIN_LENGTH || slug.length() > MAX_LENGTH
                || !slug.matches(ValidationPatterns.SLUG)) {
            return Optional.of(Problem.INVALID_FORMAT);
        }
        return RESERVED.contains(slug) ? Optional.of(Problem.RESERVED) : Optional.empty();
    }
}
