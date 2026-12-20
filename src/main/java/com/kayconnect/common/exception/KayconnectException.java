package com.kayconnect.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception métier de base. Chaque sous-classe porte un statut HTTP et un code d'erreur stable,
 * exploitable par les clients de l'API.
 */
public abstract class KayconnectException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected KayconnectException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
