package com.kayconnect.organizations.web;

import com.kayconnect.common.validation.TimeZoneId;
import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.organizations.domain.OrganizationSettings;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Paramètres de l'organisation ; les valeurs absentes prennent la valeur par défaut")
public record OrganizationSettingsPayload(
        @Schema(example = "fr") @Pattern(regexp = ValidationPatterns.LOCALE) String defaultLocale,
        @Schema(example = "Africa/Dakar") @TimeZoneId String timezone) {

    OrganizationSettings toSettings() {
        return new OrganizationSettings(defaultLocale, timezone);
    }

    static OrganizationSettingsPayload from(OrganizationSettings settings) {
        return new OrganizationSettingsPayload(settings.defaultLocale(), settings.timezone());
    }
}
