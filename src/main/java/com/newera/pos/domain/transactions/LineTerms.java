package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;
import java.time.LocalDate;

/**
 * Terms of one rental line after the period is chosen: fee, due date and deposit (contract 14, BR-15).
 * {@code valid} is false when the period is not one of the allowed ones (1, 3 or 7 days).
 */
public record LineTerms(boolean valid, int days, Money rentalFee, LocalDate dueDate, Money deposit) {

    public static LineTerms invalid() {
        return new LineTerms(false, 0, Money.ZERO, null, Money.ZERO);
    }
}
