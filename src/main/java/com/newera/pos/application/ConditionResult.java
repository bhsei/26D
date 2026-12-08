package com.newera.pos.application;

import com.newera.pos.domain.shared.Money;

/**
 * ConditionResult: answer of {@code recordCondition} (Contract 26, dsd_uc5_record_condition): each part of the
 * calculation (days late, late fee, its tax, refund, amount still due) and the mark "tax to be corrected" (IR-05).
 * DAMAGE_PENDING: the item is damaged; a store manager must confirm it (confirmDamage) before the refund is known.
 */
public record ConditionResult(Status status, int daysLate, Money lateFee, Money lateFeeTax, Money refundTotal,
                              Money amountDue, boolean taxToBeCorrected) {

    public enum Status { CALCULATED, DAMAGE_PENDING }
}
