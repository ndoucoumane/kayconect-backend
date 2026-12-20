package com.kayconnect.memberships.domain;

public enum InvitationStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    REVOKED,
    /** Calculé, jamais stocké : invitation en attente dont la date de validité est dépassée. */
    EXPIRED
}
