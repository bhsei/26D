package com.newera.pos.application;

import com.newera.pos.domain.shared.Money;

/**
 * TotalResult: answer of {@code endSale} (Contract 3, dsd_uc1_endSale): subtotal, tax, total and the mark "tax to be
 * corrected" when the default tax rate was used (IR-05, NFR-15). NO_LINES is answered with 409 (6a).
 */
public record TotalResult(Status status, Money subtotal, Money tax, Money total, boolean taxToBeCorrected) {

    public enum Status { OK, NO_LINES }

    public static TotalResult ok(Money subtotal, Money tax, Money total, boolean taxToBeCorrected) {
        return new TotalResult(Status.OK, subtotal, tax, total, taxToBeCorrected);
    }

    public static TotalResult noLines() {
        return new TotalResult(Status.NO_LINES, null, null, null, false);
    }
}
