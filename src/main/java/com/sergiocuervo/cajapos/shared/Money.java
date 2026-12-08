package com.sergiocuervo.cajapos.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Utilidades para manejar dinero siempre con 2 decimales.
 */
public final class Money {

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private Money() {
    }

    public static BigDecimal of(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
