package com.sergiocuervo.cajapos.product;

import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.shared.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Código de barras o código interno. */
    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;

    @Column(nullable = false)
    private boolean active;

    /**
     * Bloqueo optimista: si dos ventas descuentan el mismo producto al mismo tiempo,
     * la segunda falla en lugar de dejar el inventario con un valor equivocado.
     */
    @Version
    private long version;

    protected Product() {
        // requerido por JPA
    }

    public Product(String code, String name, BigDecimal price, int stock) {
        this.code = code;
        this.name = name;
        this.price = validPrice(price);
        this.stock = validStock(stock);
        this.active = true;
    }

    public void update(String name, BigDecimal price, boolean active) {
        this.name = name;
        this.price = validPrice(price);
        this.active = active;
    }

    public void decreaseStock(int quantity) {
        if (!active) {
            throw new BusinessRuleException("El producto " + name + " no está disponible para la venta");
        }
        if (quantity > stock) {
            throw new BusinessRuleException("Stock insuficiente para " + name + ": disponible " + stock);
        }
        stock -= quantity;
    }

    public void increaseStock(int quantity) {
        stock += quantity;
    }

    public void adjustStock(int newStock) {
        this.stock = validStock(newStock);
    }

    private static BigDecimal validPrice(BigDecimal price) {
        if (price == null || price.signum() <= 0) {
            throw new BusinessRuleException("El precio debe ser mayor que cero");
        }
        return Money.of(price);
    }

    private static int validStock(int stock) {
        if (stock < 0) {
            throw new BusinessRuleException("El stock no puede ser negativo");
        }
        return stock;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    public boolean isActive() { return active; }
}
