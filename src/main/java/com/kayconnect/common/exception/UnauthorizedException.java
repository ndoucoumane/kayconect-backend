package com.kayconnect.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Aucun utilisateur authentifié valide.
 */
public class UnauthorizedException extends KayconnectException {

    public UnauthorizedException(String code, String message) {
        super(HttpStatus.UNAUTHORIZED, code, message);
    }
}
