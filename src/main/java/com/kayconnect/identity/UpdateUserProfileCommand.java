package com.kayconnect.identity;

import com.kayconnect.common.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Mise à jour des informations personnelles. L'email n'est pas modifiable ici (lot 2 : vérification).
 */
public record UpdateUserProfileCommand(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Pattern(regexp = ValidationPatterns.E164_PHONE) String phone,
        @NotBlank @Pattern(regexp = ValidationPatterns.LOCALE) String locale) {
}
