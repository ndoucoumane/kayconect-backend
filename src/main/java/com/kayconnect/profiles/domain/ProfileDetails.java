package com.kayconnect.profiles.domain;

/**
 * Informations modifiables d'un profil professionnel.
 */
public record ProfileDetails(
        String firstName,
        String lastName,
        String jobTitle,
        String companyName,
        String industry,
        String bio,
        String phone,
        String whatsapp,
        String professionalEmail,
        String website,
        String addressLine,
        String city,
        String countryCode) {
}
