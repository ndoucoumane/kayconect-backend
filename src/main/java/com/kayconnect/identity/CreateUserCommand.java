package com.kayconnect.identity;

import com.kayconnect.common.validation.ValidationPatterns;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Données de création d'un utilisateur. {@code locale} est optionnelle (français par défaut).
 */
public record CreateUserCommand(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Pattern(regexp = ValidationPatterns.E164_PHONE) String phone,
        @Pattern(regexp = ValidationPatterns.LOCALE) String locale) {

    /** Les espaces autour de l'email (copier-coller) sont retirés avant validation. */
    public CreateUserCommand {
        email = email == null ? null : email.strip();
    }
}
