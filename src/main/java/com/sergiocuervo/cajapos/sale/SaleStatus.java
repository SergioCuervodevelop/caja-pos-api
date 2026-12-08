package com.sergiocuervo.cajapos.sale;

public enum SaleStatus {
    COMPLETED,
    /** Anulada por un administrador: el inventario se devuelve y no suma en el cierre. */
    VOIDED
}
