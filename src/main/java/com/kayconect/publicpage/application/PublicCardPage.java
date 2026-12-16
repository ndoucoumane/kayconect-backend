package com.kayconect.publicpage.application;

import com.kayconect.design.ResolvedDesign;
import com.kayconect.profiles.PublicProfile;

/**
 * Contenu public d'une carte active.
 */
public record PublicCardPage(
        String publicId,
        String permanentUrl,
        String alias,
        String aliasUrl,
        String headline,
        PublicProfile profile,
        ContactActions actions,
        ResolvedDesign design) {
}
