package com.sergiocuervo.cajapos.cashsession;

import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.shared.Money;
import com.sergiocuervo.cajapos.user.User;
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
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Turno de caja de un cajero: se abre con una base de efectivo y se cierra con el arqueo
 * (conteo del dinero físico). La diferencia indica faltante (negativa) o sobrante (positiva).
 */
@Entity
@Table(name = "cash_sessions")
public class CashSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cashier_id")
    private User cashier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CashSessionStatus status;

    @Column(name = "opening_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal openingAmount;

    @Column(name = "opened_at", nullable = false)
    private LocalDateTime openedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "counted_amount", precision = 12, scale = 2)
    private BigDecimal countedAmount;

    @Column(name = "expected_amount", precision = 12, scale = 2)
    private BigDecimal expectedAmount;

    @Column(precision = 12, scale = 2)
    private BigDecimal difference;

    protected CashSession() {
        // requerido por JPA
    }

    public static CashSession open(User cashier, BigDecimal openingAmount) {
        if (openingAmount == null || openingAmount.signum() < 0) {
            throw new BusinessRuleException("La base de caja no puede ser negativa");
        }
        CashSession session = new CashSession();
        session.cashier = cashier;
        session.status = CashSessionStatus.OPEN;
        session.openingAmount = Money.of(openingAmount);
        session.openedAt = LocalDateTime.now();
        return session;
    }

    /** Efectivo que debería haber en el cajón: la base más las ventas pagadas en efectivo. */
    public BigDecimal expectedCash(BigDecimal cashSalesTotal) {
        return Money.of(openingAmount.add(cashSalesTotal));
    }

    public void close(BigDecimal countedAmount, BigDecimal cashSalesTotal) {
        ensureOpen();
        if (countedAmount == null || countedAmount.signum() < 0) {
            throw new BusinessRuleException("El efectivo contado no puede ser negativo");
        }
        this.countedAmount = Money.of(countedAmount);
        this.expectedAmount = expectedCash(cashSalesTotal);
        this.difference = this.countedAmount.subtract(this.expectedAmount);
        this.status = CashSessionStatus.CLOSED;
        this.closedAt = LocalDateTime.now();
    }

    public void ensureOpen() {
        if (!isOpen()) {
            throw new BusinessRuleException("La caja #" + id + " ya está cerrada");
        }
    }

    public boolean isOpen() {
        return status == CashSessionStatus.OPEN;
    }

    public boolean belongsTo(Long userId) {
        return cashier.getId().equals(userId);
    }

    public Long getId() { return id; }
    public User getCashier() { return cashier; }
    public CashSessionStatus getStatus() { return status; }
    public BigDecimal getOpeningAmount() { return openingAmount; }
    public LocalDateTime getOpenedAt() { return openedAt; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public BigDecimal getCountedAmount() { return countedAmount; }
    public BigDecimal getExpectedAmount() { return expectedAmount; }
    public BigDecimal getDifference() { return difference; }
}
