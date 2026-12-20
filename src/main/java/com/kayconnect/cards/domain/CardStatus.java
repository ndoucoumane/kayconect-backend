package com.kayconnect.cards.domain;

public enum CardStatus {
    /** En préparation, jamais exposée. */
    DRAFT,
    /** Publiée : accessible publiquement si son profil est actif. */
    ACTIVE,
    /** Suspendue temporairement (ex. carte physique perdue) ; peut être réactivée. */
    SUSPENDED,
    /** Archivée définitivement ; son URL ne sera plus jamais active. */
    ARCHIVED
}
