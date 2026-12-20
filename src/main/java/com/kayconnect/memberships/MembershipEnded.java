package com.kayconnect.memberships;

import java.util.UUID;

/**
 * Publié (dans la transaction courante) quand un collaborateur quitte une organisation ou en est
 * retiré. Les autres modules en tirent les conséquences (cartes d'entreprise, profils rattachés).
 */
public record MembershipEnded(UUID organizationId, UUID userId, UUID membershipId) {
}
