package com.kayconnect.authentication.web;

import com.kayconnect.authentication.application.PasswordPolicy;
import com.kayconnect.authentication.application.RegistrationCommand;
import com.kayconnect.common.validation.ValidationPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @Schema(example = "awa.diop@example.sn") @NotBlank @Email @Size(max = 254) String email,
        @Schema(description = "10 à 128 caractères", example = "un-mot-de-passe-solide")
        @NotBlank @Size(min = PasswordPolicy.MIN_LENGTH, max = PasswordPolicy.MAX_LENGTH) String password,
        @Schema(example = "Awa") @NotBlank @Size(max = 100) String firstName,
        @Schema(example = "Diop") @NotBlank @Size(max = 100) String lastName,
        @Schema(example = "+221771234567") @Pattern(regexp = ValidationPatterns.E164_PHONE) String phone,
        @Schema(example = "fr") @Pattern(regexp = ValidationPatterns.LOCALE) String locale) {

    public RegisterRequest {
        email = email == null ? null : email.strip();
    }

    RegistrationCommand toCommand() {
        return new RegistrationCommand(email, password, firstName, lastName, phone, locale);
    }
}
