package com.kayconnect.contacts.web;

import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.contacts.application.ContactRequestForm;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PublicContactRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Email @Size(max = 254) String email,
        @Pattern(regexp = ValidationPatterns.E164_PHONE) String phone,
        @Size(max = 150) String company,
        @Size(max = 150) String jobTitle,
        @Size(max = 1000) String message,
        @Schema(description = "Accord explicite et obligatoire pour transmettre ses coordonnées") boolean consent,
        @Schema(description = "Accord facultatif pour des communications commerciales") boolean marketingConsent,
        @Schema(description = "Champ anti-robot : à laisser vide (masqué dans le formulaire)") String website) {

    public PublicContactRequest {
        email = email == null ? null : email.strip();
    }

    ContactRequestForm toForm() {
        return new ContactRequestForm(firstName, lastName, email, phone, company, jobTitle, message, consent,
                marketingConsent, website);
    }
}
