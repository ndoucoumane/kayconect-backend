package com.kayconect.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Aucun utilisateur authentifié valide.
 */
public class UnauthorizedException extends KayconectException {

    public UnauthorizedException(String code, String message) {
        super(HttpStatus.UNAUTHORIZED, code, message);
    }
}
