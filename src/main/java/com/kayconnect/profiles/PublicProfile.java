package com.kayconnect.profiles;

import java.util.List;

/**
 * Profil tel qu'il peut être montré au public : uniquement les informations marquées
 * {@code PUBLIC}. Une coordonnée privée vaut {@code null} ; les liens, réseaux et documents privés
 * sont absents. Aucun identifiant interne n'y figure.
 *
 * @param photoUrl URL de lecture temporaire de la photo, ou {@code null}
 */
public record PublicProfile(
        String slug,
        String firstName,
        String lastName,
        String jobTitle,
        String companyName,
        String industry,
        String bio,
        String phone,
        String whatsapp,
        String email,
        String website,
        String addressLine,
        String city,
        String countryCode,
        String photoUrl,
        List<SocialLink> socialLinks,
        List<Link> links,
        List<Document> documents) {

    public record SocialLink(String platform, String url) {
    }

    public record Link(String type, String label, String url, String description) {
    }

    public record Document(String title, String contentType, long sizeBytes, String url) {
    }

    /** Photo à intégrer dans une vCard. */
    public record Photo(byte[] content, String contentType) {
    }
}
