package com.sergiocuervo.cajapos.sale;

import com.sergiocuervo.cajapos.cashsession.CashSession;
import com.sergiocuervo.cajapos.product.Product;
import com.sergiocuervo.cajapos.sale.Sale.SaleLine;
import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.user.Role;
import com.sergiocuervo.cajapos.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SaleTest {

    private User cashier;
    private CashSession session;
    private Product rice;
    private Product coffee;

    @BeforeEach
    void setUp() {
        cashier = new User("cajero", "hash", "Cajero", Role.CASHIER);
        session = CashSession.open(cashier, new BigDecimal("100000"));
        rice = new Product("001", "Arroz", new BigDecimal("3200"), 10);
        coffee = new Product("002", "Café", new BigDecimal("9800"), 5);
    }

    @Test
    void cashSaleCalculatesTotalAndChangeAndDecreasesStock() {
        Sale sale = Sale.register(session, cashier,
                List.of(new SaleLine(rice, 2), new SaleLine(coffee, 1)),
                PaymentMethod.CASH, new BigDecimal("20000"));

        assertThat(sale.getTotal()).isEqualByComparingTo("16200");
        assertThat(sale.getChange()).isEqualByComparingTo("3800");
        assertThat(sale.getStatus()).isEqualTo(SaleStatus.COMPLETED);
        assertThat(rice.getStock()).isEqualTo(8);
        assertThat(coffee.getStock()).isEqualTo(4);
    }

    @Test
    void cardSaleChargesExactAmountWithoutChange() {
        Sale sale = Sale.register(session, cashier, List.of(new SaleLine(coffee, 2)),
                PaymentMethod.CARD, null);

        assertThat(sale.getAmountReceived()).isEqualByComparingTo("19600");
        assertThat(sale.getChange()).isEqualByComparingTo("0");
    }

    @Test
    void repeatedProductIsMergedIntoOneItem() {
        Sale sale = Sale.register(session, cashier,
                List.of(new SaleLine(rice, 1), new SaleLine(rice, 3)),
                PaymentMethod.CARD, null);

        assertThat(sale.getItems()).hasSize(1);
        assertThat(sale.getItems().get(0).getQuantity()).isEqualTo(4);
        assertThat(rice.getStock()).isEqualTo(6);
    }

    @Test
    void cashBelowTotalIsRejected() {
        assertThatThrownBy(() -> Sale.register(session, cashier, List.of(new SaleLine(coffee, 1)),
                PaymentMethod.CASH, new BigDecimal("5000")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("no alcanza");
    }

    @Test
    void cannotSellMoreThanStock() {
        assertThatThrownBy(() -> Sale.register(session, cashier, List.of(new SaleLine(coffee, 6)),
                PaymentMethod.CARD, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Stock insuficiente");
    }

    @Test
    void cannotSellInactiveProduct() {
        coffee.update("Café", new BigDecimal("9800"), false);

        assertThatThrownBy(() -> Sale.register(session, cashier, List.of(new SaleLine(coffee, 1)),
                PaymentMethod.CARD, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("no está disponible");
    }

    @Test
    void cannotSellOnClosedSession() {
        session.close(new BigDecimal("100000"), BigDecimal.ZERO);

        assertThatThrownBy(() -> Sale.register(session, cashier, List.of(new SaleLine(rice, 1)),
                PaymentMethod.CARD, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("cerrada");
    }

    @Test
    void voidingRestoresStock() {
        Sale sale = Sale.register(session, cashier, List.of(new SaleLine(rice, 3)), PaymentMethod.CARD, null);

        sale.voidSale("Cliente se arrepintió");

        assertThat(sale.getStatus()).isEqualTo(SaleStatus.VOIDED);
        assertThat(sale.getVoidReason()).isEqualTo("Cliente se arrepintió");
        assertThat(rice.getStock()).isEqualTo(10);
    }

    @Test
    void cannotVoidTwice() {
        Sale sale = Sale.register(session, cashier, List.of(new SaleLine(rice, 1)), PaymentMethod.CARD, null);
        sale.voidSale("Error");

        assertThatThrownBy(() -> sale.voidSale("Otra vez"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ya está anulada");
        assertThat(rice.getStock()).isEqualTo(10);
    }

    @Test
    void cannotVoidSaleOfClosedSession() {
        Sale sale = Sale.register(session, cashier, List.of(new SaleLine(rice, 1)), PaymentMethod.CARD, null);
        session.close(new BigDecimal("100000"), BigDecimal.ZERO);

        assertThatThrownBy(() -> sale.voidSale("Tarde"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("caja cerrada");
    }

    @Test
    void quantityMustBePositive() {
        assertThatThrownBy(() -> new SaleLine(rice, 0)).isInstanceOf(BusinessRuleException.class);
    }
}
