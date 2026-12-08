package com.sergiocuervo.cajapos.shared;

/**
 * Se lanza cuando no existe el recurso pedido (responde 404).
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
