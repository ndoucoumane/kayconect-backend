package com.kayconnect.design.domain;

public enum TemplateStatus {
    /** En préparation : hors catalogue. */
    DRAFT,
    /** Au catalogue : peut être choisi pour une carte. */
    PUBLISHED,
    /** Retiré : hors catalogue, ne peut plus être choisi ; les cartes qui l'utilisent le conservent. */
    RETIRED
}
