package com.sergiocuervo.cajapos.sale;

import com.sergiocuervo.cajapos.cashsession.CashSession;
import com.sergiocuervo.cajapos.product.Product;
import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.shared.Money;
import com.sergiocuervo.cajapos.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "sales")
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cash_session_id")
    private CashSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cashier_id")
    private User cashier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SaleStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "amount_received", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountReceived;

    @Column(name = "change_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal change;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "void_reason", length = 200)
    private String voidReason;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SaleItem> items = new ArrayList<>();

    protected Sale() {
        // requerido por JPA
    }

    /**
     * Registra una venta completa: valida la caja, descuenta inventario, calcula total y vueltas.
     * Si una regla falla no se modifica nada (la transacción del servicio se revierte).
     */
    public static Sale register(CashSession session, User cashier, List<SaleLine> lines,
                                PaymentMethod paymentMethod, BigDecimal amountReceived) {
        session.ensureOpen();
        if (lines == null || lines.isEmpty()) {
            throw new BusinessRuleException("La venta debe tener al menos un producto");
        }

        Sale sale = new Sale();
        sale.session = session;
        sale.cashier = cashier;
        sale.paymentMethod = paymentMethod;
        sale.createdAt = LocalDateTime.now();

        // Si el mismo producto viene en varias líneas se suma en una sola
        Map<Product, Integer> quantities = new LinkedHashMap<>();
        for (SaleLine line : lines) {
            quantities.merge(line.product(), line.quantity(), Integer::sum);
        }
        quantities.forEach((product, quantity) -> {
            product.decreaseStock(quantity);
            sale.items.add(new SaleItem(sale, product, quantity));
        });

        sale.total = Money.of(sale.items.stream().map(SaleItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        sale.registerPayment(amountReceived);
        sale.status = SaleStatus.COMPLETED;
        return sale;
    }

    private void registerPayment(BigDecimal received) {
        if (paymentMethod != PaymentMethod.CASH) {
            // Tarjeta y transferencia se cobran por el valor exacto
            amountReceived = total;
            change = Money.ZERO;
            return;
        }
        if (received == null || received.compareTo(total) < 0) {
            throw new BusinessRuleException("El efectivo recibido no alcanza para pagar el total de " + total);
        }
        amountReceived = Money.of(received);
        change = amountReceived.subtract(total);
    }

    /** Solo se anula mientras la caja sigue abierta, para no alterar un arqueo ya cerrado. */
    public void voidSale(String reason) {
        if (status == SaleStatus.VOIDED) {
            throw new BusinessRuleException("La venta " + id + " ya está anulada");
        }
        if (!session.isOpen()) {
            throw new BusinessRuleException("No se puede anular una venta de una caja cerrada");
        }
        items.forEach(item -> item.getProduct().increaseStock(item.getQuantity()));
        status = SaleStatus.VOIDED;
        voidedAt = LocalDateTime.now();
        voidReason = reason;
    }

    public Long getId() { return id; }
    public CashSession getSession() { return session; }
    public User getCashier() { return cashier; }
    public SaleStatus getStatus() { return status; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getAmountReceived() { return amountReceived; }
    public BigDecimal getChange() { return change; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getVoidedAt() { return voidedAt; }
    public String getVoidReason() { return voidReason; }
    public List<SaleItem> getItems() { return Collections.unmodifiableList(items); }

    public record SaleLine(Product product, int quantity) {

        public SaleLine {
            if (quantity <= 0) {
                throw new BusinessRuleException("La cantidad debe ser mayor que cero");
            }
        }
    }
}
