package com.sergiocuervo.cajapos.shared;

/**
 * Se lanza cuando una operación viola una regla del negocio (responde 409).
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
