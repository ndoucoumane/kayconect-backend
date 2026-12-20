package com.kayconnect.cards.domain;

import java.security.SecureRandom;

/**
 * Génère les identifiants publics des cartes : 12 caractères base62 tirés par un générateur
 * cryptographique (environ 71 bits), donc non prévisibles et non énumérables.
 */
public final class PublicIds {

    public static final int LENGTH = 12;
    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PublicIds() {
    }

    public static String generate() {
        StringBuilder id = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            id.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return id.toString();
    }

    public static boolean isWellFormed(String value) {
        return value != null && value.matches("^[0-9A-Za-z]{" + LENGTH + "}$");
    }
}
