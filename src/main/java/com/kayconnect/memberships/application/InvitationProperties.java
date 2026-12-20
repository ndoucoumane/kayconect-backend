package com.kayconnect.memberships.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des invitations ({@code kayconnect.invitations.*}).
 */
@Validated
@ConfigurationProperties("kayconnect.invitations")
public record InvitationProperties(@NotNull Duration ttl, @NotNull Duration resendCooldown) {
}
