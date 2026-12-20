package com.kayconnect.cards.application;

/**
 * @param reason {@code INVALID_FORMAT}, {@code RESERVED} ou {@code TAKEN} si indisponible
 */
public record AliasAvailability(String alias, boolean available, String reason) {
}
