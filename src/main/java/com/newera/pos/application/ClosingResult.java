package com.newera.pos.application;

import com.newera.pos.domain.shared.Money;

/**
 * ClosingResult: answer of {@code enterClosingCash(amount)} (Contract 20, DSD closeSession).
 * OK with the expected cash and the difference; INVALID_AMOUNT (3a, 400); NO_SESSION (409).
 */
public record ClosingResult(Status status, Money expected, Money difference) {

    public enum Status { OK, INVALID_AMOUNT, NO_SESSION }

    public static ClosingResult ok(Money expected, Money difference) {
        return new ClosingResult(Status.OK, expected, difference);
    }

    public static ClosingResult of(Status status) {
        return new ClosingResult(status, null, null);
    }
}
