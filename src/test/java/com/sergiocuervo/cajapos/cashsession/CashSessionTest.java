package com.sergiocuervo.cajapos.cashsession;

import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.user.Role;
import com.sergiocuervo.cajapos.user.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CashSessionTest {

    private final User cashier = new User("cajero", "hash", "Cajero", Role.CASHIER);

    @Test
    void closingWithShortageGivesNegativeDifference() {
        CashSession session = CashSession.open(cashier, new BigDecimal("50000"));

        // Base 50.000 + ventas en efectivo 30.000 = 80.000 esperados; se contaron 78.000
        session.close(new BigDecimal("78000"), new BigDecimal("30000"));

        assertThat(session.getStatus()).isEqualTo(CashSessionStatus.CLOSED);
        assertThat(session.getExpectedAmount()).isEqualByComparingTo("80000");
        assertThat(session.getDifference()).isEqualByComparingTo("-2000");
        assertThat(session.getClosedAt()).isNotNull();
    }

    @Test
    void closingWithExactCashGivesZeroDifference() {
        CashSession session = CashSession.open(cashier, new BigDecimal("50000"));

        session.close(new BigDecimal("50000"), BigDecimal.ZERO);

        assertThat(session.getDifference()).isEqualByComparingTo("0");
    }

    @Test
    void cannotCloseTwice() {
        CashSession session = CashSession.open(cashier, BigDecimal.ZERO);
        session.close(BigDecimal.ZERO, BigDecimal.ZERO);

        assertThatThrownBy(() -> session.close(BigDecimal.ZERO, BigDecimal.ZERO))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void openingAmountCannotBeNegative() {
        assertThatThrownBy(() -> CashSession.open(cashier, new BigDecimal("-1")))
                .isInstanceOf(BusinessRuleException.class);
    }
}
