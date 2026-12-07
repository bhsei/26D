package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;

/** Totals of a completed rental: total = fee + tax + deposit (contract 15, BR-10). */
public record RentalTotals(Money fee, Money tax, Money deposit, Money total, boolean taxToBeCorrected) {
}
