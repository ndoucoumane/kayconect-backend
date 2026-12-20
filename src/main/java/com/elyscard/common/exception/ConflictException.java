package com.elyscard.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Opération en conflit avec l'état actuel des données (doublon, invariant métier).
 */
public class ConflictException extends ElysCardException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
