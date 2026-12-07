package com.newera.pos.domain.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Money: an amount as a whole number of cents, so amounts are exact (DR-17, data model §6).
 * Design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Rounding: half up, as the tax of one line (data model §6, SRS question 8).
 */
public final class Money {

    public static final Money ZERO = new Money(0);

    private final long cents;

    private Money(long cents) {
        this.cents = cents;
    }

    public static Money ofCents(long cents) {
        return new Money(cents);
    }

    public long cents() {
        return cents;
    }

    public boolean isNegative() {
        return cents < 0;
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(cents, other.cents));
    }

    public Money minus(Money other) {
        return new Money(Math.subtractExact(cents, other.cents));
    }

    public Money times(BigDecimal factor) {
        BigDecimal result = BigDecimal.valueOf(cents).multiply(factor).setScale(0, RoundingMode.HALF_UP);
        return new Money(result.longValueExact());
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Money other && other.cents == cents;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(cents);
    }

    @Override
    public String toString() {
        long abs = Math.abs(cents);
        return (cents < 0 ? "-" : "") + (abs / 100) + "." + String.format("%02d", abs % 100);
    }
}
