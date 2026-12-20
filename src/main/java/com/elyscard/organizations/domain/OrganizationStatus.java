package com.elyscard.organizations.domain;

public enum OrganizationStatus {
    ACTIVE,
    /** Bloquée par l'administration ElysCard : lecture seule pour ses membres. */
    SUSPENDED,
    /** Fermée ; les données sont conservées. Lecture seule. */
    ARCHIVED
}
