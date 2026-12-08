package com.sergiocuervo.cajapos.cashsession;

import com.sergiocuervo.cajapos.sale.PaymentMethod;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class CashSessionDtos {

    private CashSessionDtos() {
    }

    public record OpenCashSessionRequest(
            @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal openingAmount) {
    }

    public record CloseCashSessionRequest(
            @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal countedAmount) {
    }

    public record CashSessionResponse(Long id, String cashier, CashSessionStatus status,
                                      LocalDateTime openedAt, LocalDateTime closedAt, BigDecimal openingAmount,
                                      BigDecimal expectedAmount, BigDecimal countedAmount, BigDecimal difference) {

        public static CashSessionResponse from(CashSession session) {
            return new CashSessionResponse(session.getId(), session.getCashier().getUsername(), session.getStatus(),
                    session.getOpenedAt(), session.getClosedAt(), session.getOpeningAmount(),
                    session.getExpectedAmount(), session.getCountedAmount(), session.getDifference());
        }
    }

    /**
     * Resumen de la caja. Con la caja abierta muestra el efectivo esperado hasta el momento;
     * al cerrarla incluye el arqueo (contado y diferencia).
     */
    public record CashSessionReport(Long id, String cashier, CashSessionStatus status,
                                    LocalDateTime openedAt, LocalDateTime closedAt, BigDecimal openingAmount,
                                    long salesCount, long voidedSalesCount, BigDecimal salesTotal,
                                    List<PaymentMethodTotal> byPaymentMethod,
                                    BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference) {
    }

    public record PaymentMethodTotal(PaymentMethod method, long count, BigDecimal total) {
    }
}
