package com.kayconnect.contacts.domain;

import java.time.LocalDate;

/**
 * Informations modifiables d'un contact.
 */
public record ContactDetails(
        String firstName,
        String lastName,
        String company,
        String jobTitle,
        String email,
        String phone,
        String website,
        String city,
        String countryCode,
        ContactCategory category,
        LeadStatus leadStatus,
        LocalDate metOn,
        String metLocation) {
}
