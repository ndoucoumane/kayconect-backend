package com.kayconnect.profiles.web;

import com.kayconnect.common.validation.CountryCode;
import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.profiles.application.ProfileCommand;
import com.kayconnect.profiles.domain.ProfileDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Remplacement complet des informations (un champ absent est effacé). Le slug se modifie via
 * {@code PUT /profiles/{id}/slug}.
 */
public record UpdateProfileRequest(
        @Schema(example = "Awa") @NotBlank @Size(max = 100) String firstName,
        @Schema(example = "Diop") @NotBlank @Size(max = 100) String lastName,
        @Schema(example = "Directrice commerciale") @Size(max = 150) String jobTitle,
        @Schema(example = "Keblink Digital") @Size(max = 150) String companyName,
        @Schema(example = "Services numériques") @Size(max = 100) String industry,
        @Size(max = 2000) String bio,
        @Schema(example = "+221771234567") @Pattern(regexp = ValidationPatterns.E164_PHONE) String phone,
        @Schema(example = "+221771234567") @Pattern(regexp = ValidationPatterns.E164_PHONE) String whatsapp,
        @Email @Size(max = 254) String professionalEmail,
        @Size(max = 255) @Pattern(regexp = ValidationPatterns.HTTP_URL) String website,
        @Size(max = 255) String addressLine,
        @Size(max = 100) String city,
        @Schema(example = "SN") @CountryCode String countryCode,
        @Schema(description = "Organisation associée (membre actif requis) ; absent = profil personnel")
        UUID organizationId,
        @Valid ContactVisibilityPayload contactVisibility) {

    ProfileCommand toCommand() {
        return new ProfileCommand(
                new ProfileDetails(firstName, lastName, jobTitle, companyName, industry, bio, phone, whatsapp,
                        professionalEmail, website, addressLine, city, countryCode),
                organizationId,
                contactVisibility == null ? null : contactVisibility.toDomain());
    }
}
