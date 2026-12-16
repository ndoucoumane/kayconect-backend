package com.kayconect.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Trop de tentatives : l'opération est temporairement bloquée (protection contre le brute force).
 */
public class TooManyRequestsException extends KayconectException {

    public TooManyRequestsException(String code, String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, code, message);
    }
}
