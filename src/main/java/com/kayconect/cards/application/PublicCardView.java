package com.kayconect.cards.application;

/**
 * Carte accessible publiquement. Le contenu du profil sera ajouté par la page publique (lot 6).
 */
public record PublicCardView(String publicId, String permanentUrl, String alias, String aliasUrl) {
}
