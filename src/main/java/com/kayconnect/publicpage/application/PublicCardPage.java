package com.kayconnect.publicpage.application;

import com.kayconnect.cards.CardReference;
import com.kayconnect.design.ResolvedDesign;
import com.kayconnect.organizations.OrganizationBranding;
import com.kayconnect.profiles.PublicProfile;

/**
 * Contenu public d'une carte active.
 *
 * @param card         carte (usage interne : mesure d'audience), jamais exposée telle quelle
 * @param organization identité de l'organisation pour une carte d'entreprise, sinon {@code null}
 */
public record PublicCardPage(
        CardReference card,
        String publicId,
        String permanentUrl,
        String alias,
        String aliasUrl,
        String headline,
        PublicProfile profile,
        ContactActions actions,
        ResolvedDesign design,
        OrganizationBranding organization) {
}
