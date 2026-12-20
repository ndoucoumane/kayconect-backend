package com.kayconnect.profiles.domain;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * Réseaux sociaux reconnus. L'URL d'un réseau connu doit pointer vers l'un de ses domaines.
 */
public enum SocialPlatform {
    LINKEDIN("linkedin.com"),
    X("x.com", "twitter.com"),
    FACEBOOK("facebook.com", "fb.com"),
    INSTAGRAM("instagram.com"),
    TIKTOK("tiktok.com"),
    YOUTUBE("youtube.com", "youtu.be"),
    GITHUB("github.com"),
    BEHANCE("behance.net"),
    /** Autre réseau : tout domaine accepté, plusieurs entrées possibles. */
    OTHER;

    private final List<String> domains;

    SocialPlatform(String... domains) {
        this.domains = List.of(domains);
    }

    public boolean accepts(URI url) {
        if (domains.isEmpty()) {
            return true;
        }
        String host = url.getHost() == null ? "" : url.getHost().toLowerCase(Locale.ROOT);
        return domains.stream().anyMatch(domain -> host.equals(domain) || host.endsWith("." + domain));
    }

    public boolean isUniquePerProfile() {
        return this != OTHER;
    }
}
