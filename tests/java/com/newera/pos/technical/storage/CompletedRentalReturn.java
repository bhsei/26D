package com.newera.pos.technical.storage;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.Refund;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.transactions.RentalLineItem;
import com.newera.pos.domain.transactions.RentalReturn;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A finished rental return for the tests of the storage classes. UC5 (W14) will finish the real class (recordCondition,
 * calculateRefund, complete); this one only gives the values through the getters that the repositories read, so the tests do not
 * depend on how UC5 sets them. The values that are not given are the ones of a return on time without damage.
 */
final class CompletedRentalReturn extends RentalReturn {

    private final RentalLineItem line;
    private final ItemCondition condition;
    private String damageNote;
    private int daysLate;
    private Money lateFee;
    private Money lateFeeTax;
    private Money amountKept;
    private Money amountDue;
    private Money refundTotal;
    private Employee confirmedBy;
    private Refund refund;
    private boolean complete = true;

    CompletedRentalReturn(String id, Instant when, RentalLineItem line, ItemCondition condition) {
        super(id, when);
        this.line = line;
        this.condition = condition;
        setSubtotal(Money.ZERO);
        setTax(Money.ZERO);
        setTotal(Money.ZERO);
    }

    CompletedRentalReturn late(int days, Money fee, Money tax) {
        this.daysLate = days;
        this.lateFee = fee;
        this.lateFeeTax = tax;
        setSubtotal(fee);
        setTax(tax);
        setTotal(fee.plus(tax));
        return this;
    }

    CompletedRentalReturn damaged(String note, Money kept, Employee manager) {
        this.damageNote = note;
        this.amountKept = kept;
        this.confirmedBy = manager;
        return this;
    }

    CompletedRentalReturn amounts(Money due, Money refundTotal, Refund refund) {
        this.amountDue = due;
        this.refundTotal = refundTotal;
        this.refund = refund;
        return this;
    }

    CompletedRentalReturn withTotal(Money total) {
        setTotal(total);
        return this;
    }

    @Override public String transactionType() { return "RENTAL_RETURN"; }
    @Override public boolean isComplete() { return complete; }
    @Override public RentalLineItem getRentalLine() { return line; }
    @Override public ItemCondition getCondition() { return condition; }
    @Override public String getDamageNote() { return damageNote; }
    @Override public int getDaysLate() { return daysLate; }
    @Override public Money getLateFee() { return lateFee; }
    @Override public Money getLateFeeTax() { return lateFeeTax; }
    @Override public Money getAmountKept() { return amountKept; }
    @Override public Money getAmountDue() { return amountDue; }
    @Override public Money getRefundTotal() { return refundTotal; }
    @Override public Employee getConfirmedBy() { return confirmedBy; }
    @Override public Refund getRefund() { return refund; }
    @Override public LocalDate getReturnDate() { return LocalDate.parse("2026-12-05"); }
}
