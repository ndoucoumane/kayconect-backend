package com.elyscard.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Ressource demandée introuvable, ou inaccessible dans le contexte courant.
 */
public class ResourceNotFoundException extends ElysCardException {

    public ResourceNotFoundException(String code, String message) {
        super(HttpStatus.NOT_FOUND, code, message);
    }
}
