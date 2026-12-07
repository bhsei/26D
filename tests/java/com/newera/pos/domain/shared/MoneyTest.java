package com.newera.pos.domain.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Unit tests of Money (DR-17, data model §6). */
class MoneyTest {

    @Test
    void plusAndMinusAreExact() {
        Money a = Money.ofCents(1999);
        Money b = Money.ofCents(1);
        assertEquals(Money.ofCents(2000), a.plus(b));
        assertEquals(Money.ofCents(1998), a.minus(b));
    }

    @Test
    void timesRoundsHalfUp() {
        // 7% of 2.50 = 17.5 cents -> 18 cents
        assertEquals(Money.ofCents(18), Money.ofCents(250).times(new BigDecimal("0.07")));
        // 7% of 2.20 = 15.4 cents -> 15 cents
        assertEquals(Money.ofCents(15), Money.ofCents(220).times(new BigDecimal("0.07")));
    }

    @Test
    void negativeAmount() {
        assertTrue(Money.ofCents(100).minus(Money.ofCents(101)).isNegative());
        assertFalse(Money.ZERO.isNegative());
    }

    @Test
    void textWithTwoDecimals() {
        assertEquals("12.05", Money.ofCents(1205).toString());
        assertEquals("-0.50", Money.ofCents(-50).toString());
    }
}
