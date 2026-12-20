package com.kayconnect.common.exception;

import org.springframework.http.HttpStatus;

/**
 * L'utilisateur authentifié ne dispose pas des droits nécessaires.
 */
public class ForbiddenException extends KayconnectException {

    public ForbiddenException(String code, String message) {
        super(HttpStatus.FORBIDDEN, code, message);
    }
}
