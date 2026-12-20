package com.kayconnect.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Requête valide syntaxiquement mais refusée par une règle métier.
 */
public class BusinessRuleException extends KayconnectException {

    public BusinessRuleException(String code, String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }
}
