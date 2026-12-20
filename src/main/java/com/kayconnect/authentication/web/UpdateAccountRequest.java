package com.kayconnect.authentication.web;

import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.identity.UpdateUserProfileCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Remplacement complet des informations personnelles. L'email n'est pas modifiable ici.
 */
public record UpdateAccountRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Schema(example = "+221771234567") @Pattern(regexp = ValidationPatterns.E164_PHONE) String phone,
        @Schema(example = "fr") @NotBlank @Pattern(regexp = ValidationPatterns.LOCALE) String locale) {

    UpdateUserProfileCommand toCommand() {
        return new UpdateUserProfileCommand(firstName, lastName, phone, locale);
    }
}
