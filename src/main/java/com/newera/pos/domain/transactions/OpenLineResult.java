package com.newera.pos.domain.transactions;

/**
 * OpenLineResult: answer of {@code Rental.openLine()} and {@code Rental.openLineFor(code)} (dsd_uc5_find_rental).
 * LINE: the open line that is returned (with the line); NONE: the rental or the line is already closed (5a);
 * SEVERAL: more than one line is still open and the code does not say which item (scan the item).
 */
public record OpenLineResult(Kind kind, RentalLineItem line) {

    public enum Kind { LINE, NONE, SEVERAL }

    public static OpenLineResult line(RentalLineItem line) {
        return new OpenLineResult(Kind.LINE, line);
    }

    public static OpenLineResult none() {
        return new OpenLineResult(Kind.NONE, null);
    }

    public static OpenLineResult several() {
        return new OpenLineResult(Kind.SEVERAL, null);
    }
}
