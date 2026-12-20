package com.elyscard.publicpage.application;

import com.elyscard.cards.CardReference;

/**
 * @param card carte (usage interne : mesure d'audience)
 */
public record VCardFile(CardReference card, byte[] content, String filename) {
}
