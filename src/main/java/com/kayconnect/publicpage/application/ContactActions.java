package com.kayconnect.publicpage.application;

import com.kayconnect.profiles.PublicProfile;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Liens d'action prêts à l'emploi pour la page publique. Une action n'existe que si l'information
 * correspondante est publique.
 *
 * @param call    {@code tel:+221...}
 * @param whatsapp {@code https://wa.me/221...}
 * @param email   {@code mailto:...}
 * @param vcard   chemin de téléchargement de la vCard
 * @param share   URL permanente à partager
 */
public record ContactActions(String call, String whatsapp, String email, String website, String vcard, String share) {

    static ContactActions of(PublicProfile profile, String publicId, String permanentUrl) {
        return new ContactActions(
                profile.phone() == null ? null : "tel:" + profile.phone(),
                profile.whatsapp() == null ? null : "https://wa.me/" + profile.whatsapp().substring(1),
                profile.email() == null ? null : "mailto:" + URLEncoder.encode(profile.email(), StandardCharsets.UTF_8)
                        .replace("%40", "@"),
                profile.website(),
                "/api/v1/public/cards/" + publicId + "/vcard",
                permanentUrl);
    }
}
