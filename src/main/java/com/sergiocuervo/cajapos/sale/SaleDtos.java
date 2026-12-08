package com.sergiocuervo.cajapos.sale;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class SaleDtos {

    private SaleDtos() {
    }

    /**
     * @param amountReceived efectivo entregado por el cliente; solo se usa si el pago es CASH
     */
    public record RegisterSaleRequest(
            @NotEmpty @Size(max = 100) List<@Valid @NotNull SaleLineRequest> items,
            @NotNull PaymentMethod paymentMethod,
            @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal amountReceived) {
    }

    public record SaleLineRequest(@NotNull Long productId, @NotNull @Min(1) @Max(1000) Integer quantity) {
    }

    public record VoidSaleRequest(@NotBlank @Size(max = 200) String reason) {
    }

    public record SaleItemResponse(Long productId, String productName, BigDecimal unitPrice, int quantity,
                                   BigDecimal subtotal) {

        static SaleItemResponse from(SaleItem item) {
            return new SaleItemResponse(item.getProduct().getId(), item.getProductName(), item.getUnitPrice(),
                    item.getQuantity(), item.getSubtotal());
        }
    }

    public record SaleResponse(Long id, Long cashSessionId, String cashier, SaleStatus status,
                               PaymentMethod paymentMethod, List<SaleItemResponse> items, BigDecimal total,
                               BigDecimal amountReceived, BigDecimal change, LocalDateTime createdAt,
                               LocalDateTime voidedAt, String voidReason) {

        public static SaleResponse from(Sale sale) {
            return new SaleResponse(sale.getId(), sale.getSession().getId(), sale.getCashier().getUsername(),
                    sale.getStatus(), sale.getPaymentMethod(),
                    sale.getItems().stream().map(SaleItemResponse::from).toList(),
                    sale.getTotal(), sale.getAmountReceived(), sale.getChange(), sale.getCreatedAt(),
                    sale.getVoidedAt(), sale.getVoidReason());
        }
    }
}
