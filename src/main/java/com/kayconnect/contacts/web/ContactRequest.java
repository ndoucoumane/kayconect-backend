package com.kayconnect.contacts.web;

import com.kayconnect.common.validation.CountryCode;
import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.contacts.application.ConsentInput;
import com.kayconnect.contacts.domain.ContactCategory;
import com.kayconnect.contacts.domain.ContactDetails;
import com.kayconnect.contacts.domain.LeadStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Contact (création ou remplacement complet). Un nom, un prénom ou une entreprise, et un email ou un
 * téléphone sont requis.
 */
public record ContactRequest(
        @Schema(description = "Création uniquement : organisation du contact d'entreprise ; absent = contact personnel")
        UUID organizationId,
        @Size(max = 100) String firstName,
        @Size(max = 100) String lastName,
        @Size(max = 150) String company,
        @Size(max = 150) String jobTitle,
        @Email @Size(max = 254) String email,
        @Schema(example = "+221771234567") @Pattern(regexp = ValidationPatterns.E164_PHONE) String phone,
        @Size(max = 255) @Pattern(regexp = ValidationPatterns.HTTP_URL) String website,
        @Size(max = 100) String city,
        @CountryCode String countryCode,
        @Schema(description = "PROSPECT par défaut") ContactCategory category,
        @Schema(description = "NEW par défaut") LeadStatus leadStatus,
        LocalDate metOn,
        @Size(max = 150) String metLocation,
        @Schema(description = "Liste complète (20 au plus) ; absente = inchangée") @Size(max = 20) List<@Size(max = 40) String> tags,
        @Schema(description = "La personne a consenti à l'enregistrement de ses coordonnées") boolean consentDeclared,
        @Schema(description = "La personne accepte les communications commerciales") boolean marketingConsent) {

    public ContactRequest {
        email = email == null ? null : email.strip();
    }

    ContactDetails toDetails() {
        return new ContactDetails(firstName, lastName, company, jobTitle, email, phone, website, city, countryCode,
                category, leadStatus, metOn, metLocation);
    }

    ConsentInput toConsent() {
        return new ConsentInput(consentDeclared, consentDeclared && marketingConsent);
    }
}
