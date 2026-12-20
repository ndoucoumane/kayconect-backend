package com.kayconnect.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Opération en conflit avec l'état actuel des données (doublon, invariant métier).
 */
public class ConflictException extends KayconnectException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
