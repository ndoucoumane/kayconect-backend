package com.kayconnect.profiles.web;

import com.kayconnect.profiles.domain.ContactVisibility;
import com.kayconnect.profiles.domain.Visibility;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Visibilité publique des coordonnées ; valeurs absentes = défaut (public, sauf l'adresse)")
public record ContactVisibilityPayload(
        Visibility phone, Visibility whatsapp, Visibility email, Visibility website, Visibility address) {

    ContactVisibility toDomain() {
        return new ContactVisibility(phone, whatsapp, email, website, address);
    }

    static ContactVisibilityPayload from(ContactVisibility visibility) {
        return new ContactVisibilityPayload(visibility.phone(), visibility.whatsapp(), visibility.email(),
                visibility.website(), visibility.address());
    }
}
