package com.kayconect.publicpage.application;

import com.kayconect.design.ResolvedDesign;
import com.kayconect.organizations.OrganizationBranding;
import com.kayconect.profiles.PublicProfile;

/**
 * Contenu public d'une carte active.
 *
 * @param organization identité de l'organisation pour une carte d'entreprise, sinon {@code null}
 */
public record PublicCardPage(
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
