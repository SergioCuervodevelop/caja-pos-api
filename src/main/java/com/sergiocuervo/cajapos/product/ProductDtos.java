package com.sergiocuervo.cajapos.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record CreateProductRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 100) String name,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
            @NotNull @PositiveOrZero Integer stock) {
    }

    public record UpdateProductRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
            @NotNull Boolean active) {
    }

    public record AdjustStockRequest(@NotNull @PositiveOrZero Integer stock) {
    }

    public record ProductResponse(Long id, String code, String name, BigDecimal price, int stock, boolean active) {

        public static ProductResponse from(Product product) {
            return new ProductResponse(product.getId(), product.getCode(), product.getName(),
                    product.getPrice(), product.getStock(), product.isActive());
        }
    }
}
