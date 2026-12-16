package com.kayconect.publicpage.application;

import com.kayconect.cards.CardReference;

/**
 * @param card carte (usage interne : mesure d'audience)
 */
public record VCardFile(CardReference card, byte[] content, String filename) {
}
