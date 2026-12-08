package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.Refund;
import com.newera.pos.domain.payments.RefundData;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * RentalReturn: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class RentalReturn extends Transaction {

    private LocalDate returnDate;
    private ItemCondition condition;
    private String damageNote;
    private int daysLate;
    private Money lateFee;
    private Money lateFeeTax;
    private Money amountKept;
    private Money amountDue;
    private Money refundTotal;
    private RentalLineItem rentalLine;
    private Employee confirmedBy;
    private Refund refund;

    /** Contract 22: a new rental return that is not complete. */
    public RentalReturn(String id, Instant dateTime) {
        setReceiptNumber(id);
        setDateTime(dateTime);
        setSubtotal(Money.ZERO);
        setComplete(false);
    }

    /** The rental line that is returned; answers its rental data (UC5 step 4). */
    public RentalData setRentalLine(RentalLineItem line) {
        this.rentalLine = line;
        return line.item().description().rentalData();
    }

    /** The returned line, or null before the rental is chosen. */
    public RentalLineItem getRentalLine() {
        return rentalLine;
    }

    public LocalDate getReturnDate() {
        return returnDate;
    }

    public ItemCondition getCondition() {
        return condition;
    }

    public String getDamageNote() {
        return damageNote;
    }

    public int getDaysLate() {
        return daysLate;
    }

    public Money getLateFee() {
        return lateFee;
    }

    public Money getLateFeeTax() {
        return lateFeeTax;
    }

    public Money getAmountKept() {
        return amountKept;
    }

    public Money getAmountDue() {
        return amountDue;
    }

    public Money getRefundTotal() {
        return refundTotal;
    }

    /** The store manager who confirmed the damage, or null when none was needed (rental_return_line.confirmed_by). */
    public Employee getConfirmedBy() {
        return confirmedBy;
    }

    /** The refund of the rental return, or null while there is none. */
    public Refund getRefund() {
        return refund;
    }

    public void setCustomer(Customer customer, List<Rental> openRentals) {
        throw new UnsupportedOperationException("TODO: RentalReturn.setCustomer");
    }

    public Optional<Rental> openRentalOfCustomer(String rentalID) {
        throw new UnsupportedOperationException("TODO: RentalReturn.openRentalOfCustomer");
    }

    public TaxRequest toTaxRequest() {
        throw new UnsupportedOperationException("TODO: RentalReturn.toTaxRequest");
    }

    public void applyDefaultTaxRate(BigDecimal rate) {
        throw new UnsupportedOperationException("TODO: RentalReturn.applyDefaultTaxRate");
    }

    public Money recordCondition(ItemCondition condition, String damageNote, LocalDate today) {
        throw new UnsupportedOperationException("TODO: RentalReturn.recordCondition");
    }

    public void setLateFeeTax(Money tax, boolean toBeCorrected) {
        throw new UnsupportedOperationException("TODO: RentalReturn.setLateFeeTax");
    }

    public RefundData calculateRefund() {
        throw new UnsupportedOperationException("TODO: RentalReturn.calculateRefund");
    }

    public void confirmDamage(Employee manager) {
        this.confirmedBy = manager;
    }

    public Money refundTotal() {
        return refundTotal;
    }

    public Payment rentalPayment() {
        throw new UnsupportedOperationException("TODO: RentalReturn.rentalPayment");
    }

    public Refund addRefund(RefundOutcome outcome) {
        throw new UnsupportedOperationException("TODO: RentalReturn.addRefund");
    }

    public AccountingRecord complete() {
        throw new UnsupportedOperationException("TODO: RentalReturn.complete");
    }
}
