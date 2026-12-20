package com.kayconnect.profiles.application;

/**
 * @param reason {@code INVALID_FORMAT}, {@code RESERVED} ou {@code TAKEN} si indisponible
 */
public record SlugAvailability(String slug, boolean available, String reason) {
}
