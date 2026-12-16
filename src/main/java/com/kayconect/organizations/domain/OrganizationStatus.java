package com.kayconect.organizations.domain;

public enum OrganizationStatus {
    ACTIVE,
    /** Bloquée par l'administration KayConect : lecture seule pour ses membres. */
    SUSPENDED,
    /** Fermée ; les données sont conservées. Lecture seule. */
    ARCHIVED
}
