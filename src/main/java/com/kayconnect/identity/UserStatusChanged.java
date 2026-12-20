package com.kayconnect.identity;

import java.util.UUID;

/**
 * Événement publié (dans la transaction courante) lorsque le statut d'un compte change.
 * Permet aux autres modules de réagir, par exemple en révoquant les sessions d'un compte suspendu.
 */
public record UserStatusChanged(UUID userId, UserStatus previousStatus, UserStatus newStatus) {
}
