package com.kayconect.organizations.web;

import com.kayconect.common.validation.CountryCode;
import com.kayconect.common.validation.ValidationPatterns;
import com.kayconect.organizations.domain.OrganizationDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateOrganizationRequest(
        @Schema(example = "Keblink Digital") @NotBlank @Size(max = 150) String name,
        @Size(max = 200) String legalName,
        @Schema(description = "Numéro d'immatriculation (ex. RCCM)") @Size(max = 64) String registrationNumber,
        @Schema(description = "Identifiant fiscal (ex. NINEA)") @Size(max = 64) String taxId,
        @Email @Size(max = 254) String email,
        @Schema(example = "+221771234567") @Pattern(regexp = ValidationPatterns.E164_PHONE) String phone,
        @Size(max = 255) @Pattern(regexp = ValidationPatterns.HTTP_URL) String website,
        @Size(max = 255) String addressLine,
        @Size(max = 100) String city,
        @Schema(example = "SN") @CountryCode String countryCode,
        @Size(max = 512) @Pattern(regexp = ValidationPatterns.HTTPS_URL) String logoUrl,
        @Schema(example = "#0A66C2") @Pattern(regexp = ValidationPatterns.HEX_COLOR) String brandColor,
        @Valid OrganizationSettingsPayload settings,
        @Schema(description = "Identifiant d'URL non modifiable ; généré à partir du nom s'il est absent",
                example = "keblink-digital")
        @Size(min = 3, max = 63) @Pattern(regexp = ValidationPatterns.SLUG) String slug) {

    OrganizationDetails toDetails() {
        return new OrganizationDetails(name, legalName, registrationNumber, taxId, email, phone, website,
                addressLine, city, countryCode, logoUrl, brandColor, settings == null ? null : settings.toSettings());
    }
}
