package com.kayconnect.organizations.domain;

public enum OrganizationStatus {
    ACTIVE,
    /** Bloquée par l'administration KayConnect : lecture seule pour ses membres. */
    SUSPENDED,
    /** Fermée ; les données sont conservées. Lecture seule. */
    ARCHIVED
}
