package com.elyscard.memberships.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des invitations ({@code elyscard.invitations.*}).
 */
@Validated
@ConfigurationProperties("elyscard.invitations")
public record InvitationProperties(@NotNull Duration ttl, @NotNull Duration resendCooldown) {
}
