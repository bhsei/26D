package com.newera.pos.domain.payments;

import com.newera.pos.domain.shared.Money;

/**
 * RefundData: answer of {@code RentalReturn.calculateRefund()} (Contract 26, dsd_uc5_record_condition): the refund of
 * the deposit, the amount still due when the late fee and its tax are larger than the deposit (7b), and the amount
 * of the deposit kept by the store (BR-10).
 */
public record RefundData(Money refundTotal, Money amountDue, Money amountKept) { }
