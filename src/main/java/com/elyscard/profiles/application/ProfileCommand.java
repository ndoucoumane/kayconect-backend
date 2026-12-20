package com.elyscard.profiles.application;

import com.elyscard.profiles.domain.ContactVisibility;
import com.elyscard.profiles.domain.ProfileDetails;
import java.util.UUID;

/**
 * @param organizationId organisation associée, ou {@code null} pour un profil personnel
 * @param contactVisibility visibilité des coordonnées, ou {@code null} pour les valeurs par défaut
 */
public record ProfileCommand(ProfileDetails details, UUID organizationId, ContactVisibility contactVisibility) {
}
