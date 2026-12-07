package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.Refund;
import com.newera.pos.domain.payments.RefundData;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import java.math.BigDecimal;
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

    public RentalData setRentalLine(RentalLineItem line) {
        throw new UnsupportedOperationException("TODO: RentalReturn.setRentalLine");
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
        throw new UnsupportedOperationException("TODO: RentalReturn.confirmDamage");
    }

    public Money refundTotal() {
        throw new UnsupportedOperationException("TODO: RentalReturn.refundTotal");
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
