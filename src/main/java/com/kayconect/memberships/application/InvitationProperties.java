package com.kayconect.memberships.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des invitations ({@code kayconect.invitations.*}).
 */
@Validated
@ConfigurationProperties("kayconect.invitations")
public record InvitationProperties(@NotNull Duration ttl, @NotNull Duration resendCooldown) {
}
