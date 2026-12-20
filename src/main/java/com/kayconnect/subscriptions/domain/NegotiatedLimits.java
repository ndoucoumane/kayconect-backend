package com.kayconnect.subscriptions.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Limites négociées d'un contrat sur devis (offre ENTERPRISE), qui remplacent celles de l'offre.
 */
@Embeddable
public record NegotiatedLimits(
        @Column(name = "negotiated_max_profiles") Integer maxProfiles,
        @Column(name = "negotiated_max_cards") Integer maxCards,
        @Column(name = "negotiated_max_seats") Integer maxSeats) {
}
