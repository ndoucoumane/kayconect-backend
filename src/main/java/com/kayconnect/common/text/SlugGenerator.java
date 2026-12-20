package com.kayconnect.common.text;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;

/**
 * Génère des slugs d'URL à partir d'un nom (accents retirés, minuscules, tirets).
 */
public final class SlugGenerator {

    static final int MAX_BASE_LENGTH = 50;
    private static final int MIN_LENGTH = 3;
    private static final String SUFFIX_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private SlugGenerator() {
    }

    /**
     * @param fallbackPrefix préfixe utilisé quand le résultat est trop court (ex. {@code org}, {@code profil})
     */
    public static String slugify(String value, String fallbackPrefix) {
        String slug = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (slug.length() > MAX_BASE_LENGTH) {
            slug = slug.substring(0, MAX_BASE_LENGTH).replaceAll("-+$", "");
        }
        return slug.length() < MIN_LENGTH ? fallbackPrefix + (slug.isEmpty() ? "" : "-" + slug) : slug;
    }

    /** Variante désambiguïsée : {@code base-xxxxxx}. */
    public static String withRandomSuffix(String base) {
        StringBuilder suffix = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            suffix.append(SUFFIX_ALPHABET.charAt(RANDOM.nextInt(SUFFIX_ALPHABET.length())));
        }
        return base + "-" + suffix;
    }
}
