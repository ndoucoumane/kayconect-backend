package com.kayconnect.authentication.domain;

public enum SessionRevocationReason {
    LOGOUT,
    /** Révoquée par l'utilisateur depuis la liste de ses appareils. */
    USER_REVOKED,
    /** Un refresh token déjà utilisé a été présenté : vol présumé, la session est coupée. */
    REFRESH_TOKEN_REUSE,
    PASSWORD_CHANGED,
    PASSWORD_RESET,
    ACCOUNT_SUSPENDED,
    ACCOUNT_DEACTIVATED
}
