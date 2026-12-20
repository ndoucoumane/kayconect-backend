package com.kayconnect.publicpage.application;

import com.kayconnect.cards.CardReference;

/**
 * @param card carte (usage interne : mesure d'audience)
 */
public record VCardFile(CardReference card, byte[] content, String filename) {
}
