package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.Refund;
import com.newera.pos.domain.payments.RefundData;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * RentalReturn: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * UC5 Return Rental, contracts 22 to 28 (dsd_uc5_*.puml). A rental return is for one rental line: it
 * knows the dates, the fee per day and the deposit of that line (Information Expert), so it calculates the days late,
 * the late fee (BR-16), its tax, the refund of the deposit and the amount still due (BR-10). The subtotal, tax and
 * total of the transaction are the late fee, its tax and their sum.
 */
public class RentalReturn extends Transaction {

    private LocalDate returnDate;
    private ItemCondition condition;
    private String damageNote;
    private int daysLate;
    private Money lateFee = Money.ZERO;
    private Money lateFeeTax = Money.ZERO;
    private Money amountKept = Money.ZERO;
    private Money amountDue = Money.ZERO;
    private Money refundTotal;
    private Rental rental;
    private RentalLineItem line;
    private Employee damageConfirmedBy;
    private Refund refund;
    private Customer customer;
    private List<Rental> openRentalsOfCustomer = List.of();

    /** Contract 22: a new rental return that is not complete. */
    public RentalReturn(String id, Instant dateTime) {
        setReceiptNumber(id);
        setDateTime(dateTime);
        setSubtotal(Money.ZERO);
        setTax(Money.ZERO);
        setComplete(false);
    }

    /** For the fakes of the tests. */
    protected RentalReturn() {
    }

    public Rental rental() {
        return rental;
    }

    /** The returned line, or null before the rental is chosen. */
    public RentalLineItem getRentalLine() {
        return line;
    }

    public ItemCondition getCondition() {
        return condition;
    }

    public String getDamageNote() {
        return damageNote;
    }

    public LocalDate getReturnDate() {
        return returnDate;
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

    /** The refund of the deposit, or null while it is not calculated (for the repository). */
    public Money getRefundTotal() {
        return refundTotal;
    }

    /** The store manager who confirmed the damage, or null when none was needed (rental_return_line.confirmed_by). */
    public Employee getConfirmedBy() {
        return damageConfirmedBy;
    }

    /** The refund of the rental return, or null while there is none. */
    public Refund getRefund() {
        return refund;
    }

    /**
     * Contract 23: the open line of the rental that is returned. The rental is kept too, because the refund uses the
     * tender of its payment and the rental is closed with its last line (dsd_uc5_confirm_rental_return).
     */
    public RentalLineData setRentalLine(Rental rental, RentalLineItem line) {
        requireNotComplete();
        if (this.line != null) {
            throw new IllegalStateException("the rental return already has a rental line");
        }
        if (line.isClosed()) {
            throw new IllegalArgumentException("the rental line is already closed");
        }
        this.rental = rental;
        this.line = line;
        Payment payment = rental.payment();
        return new RentalLineData(rental.transactionID(),
                rental.customer() == null ? null : rental.customer().getCustomerID(),
                line.item().getSerialNumber(), line.item().description().getName(), rental.rentalDate(),
                line.dueDate(), line.deposit(), payment == null ? null : payment.tender());
    }

    /** The returned line only, without its rental (used when a saved rental return is read back); answers its rental data. */
    public RentalData setRentalLine(RentalLineItem line) {
        this.line = line;
        return line.item().description().rentalData();
    }

    /**
     * Contract 24 (5b): the customer of the rental return and the open rentals found for that customer, from which
     * the cashier selects one (selectRental).
     */
    public void setCustomer(Customer customer, List<Rental> openRentals) {
        requireNotComplete();
        if (line != null) {
            throw new IllegalStateException("the rental return already has a rental line");
        }
        this.customer = customer;
        this.openRentalsOfCustomer = List.copyOf(openRentals);
    }

    /** The customer given by findRentalsOfCustomer (5b), or null. */
    public Customer customer() {
        return customer;
    }

    /** Contract 25: the rental with this ID, if it is one of the open rentals given to setCustomer and still open. */
    public Optional<Rental> openRentalOfCustomer(String rentalID) {
        return openRentalsOfCustomer.stream()
                .filter(r -> r.transactionID().equals(rentalID) && !r.isClosed())
                .findFirst();
    }

    /** dsd_uc5_record_condition: one line for the Tax Calculator, the late fee of the item. */
    public TaxRequest toTaxRequest() {
        requireCondition();
        return new TaxRequest(transactionID(), TaxRequest.Type.RENTAL_RETURN, returnDate,
                List.of(new TaxRequest.Line(line.item().description().getItemID(), daysLate, lateFee)));
    }

    /** 7a1: the Tax Calculator is not available; the default rate is used and the tax is to be corrected (IR-05). */
    public void applyDefaultTaxRate(BigDecimal rate) {
        setLateFeeTax(lateFee.times(rate), true);
    }

    /**
     * Contract 26: the condition of the item, the return date and the days after the due date; the late fee is days
     * late x fee per day (BR-16). The item status does not change here. Answers the late fee.
     */
    public Money recordCondition(ItemCondition condition, String damageNote, LocalDate today) {
        requireNotComplete();
        if (line == null) {
            throw new IllegalStateException("the rental is not found yet");
        }
        if (condition != ItemCondition.UNDAMAGED && condition != ItemCondition.DAMAGED) {
            throw new IllegalArgumentException("the condition of a rented item is UNDAMAGED or DAMAGED");
        }
        if (condition == ItemCondition.DAMAGED && (damageNote == null || damageNote.isBlank())) {
            throw new IllegalArgumentException("a damaged item needs a note (FR-52)");
        }
        this.condition = condition;
        this.damageNote = condition == ItemCondition.DAMAGED ? damageNote : null;
        this.returnDate = today;
        this.daysLate = (int) Math.max(0, ChronoUnit.DAYS.between(line.dueDate(), today));
        this.lateFee = line.feePerDay().times(BigDecimal.valueOf(daysLate));
        this.lateFeeTax = Money.ZERO;
        this.refundTotal = null;
        this.damageConfirmedBy = null;
        setTaxToBeCorrected(false);
        return lateFee;
    }

    /** The tax of the late fee, from the Tax Calculator (toBeCorrected = false) or with the default rate. */
    public void setLateFeeTax(Money tax, boolean toBeCorrected) {
        requireCondition();
        this.lateFeeTax = tax;
        setTaxToBeCorrected(toBeCorrected);
    }

    /**
     * Contract 26, undamaged item: refund = deposit - late fee - tax, never below zero (BR-10); when the late fee and
     * its tax are larger than the deposit, the difference is still due (7b).
     */
    public RefundData calculateRefund() {
        requireCondition();
        if (condition == ItemCondition.DAMAGED) {
            throw new IllegalStateException("the refund of a damaged item is set by the store manager (confirmDamage)");
        }
        Money charges = lateFee.plus(lateFeeTax);
        Money rest = line.deposit().minus(charges);
        if (rest.isNegative()) {
            refundTotal = Money.ZERO;
            amountDue = Money.ZERO.minus(rest);
            amountKept = line.deposit();
        } else {
            refundTotal = rest;
            amountDue = Money.ZERO;
            amountKept = charges;
        }
        return new RefundData(refundTotal, amountDue, amountKept);
    }

    /** Contract 27: the store manager confirms the damage; the whole deposit is kept, no refund, no late fee due (6a). */
    public void confirmDamage(Employee manager) {
        requireCondition();
        if (condition != ItemCondition.DAMAGED) {
            throw new IllegalStateException("the item is not recorded as damaged");
        }
        this.damageConfirmedBy = manager;
        this.amountKept = line.deposit();
        this.refundTotal = Money.ZERO;
        this.amountDue = Money.ZERO;
    }

    /** The refund of the deposit, once it is known (calculateRefund or confirmDamage). */
    public Money refundTotal() {
        if (refundTotal == null) {
            throw new IllegalStateException("the refund is not calculated yet");
        }
        return refundTotal;
    }

    /** The payment of the rental: the refund uses its tender (BR-08). */
    public Payment rentalPayment() {
        return rental.payment();
    }

    /** dsd_uc5_confirm_rental_return: the refund of the deposit with the tender of the rental (Creator). */
    public Refund addRefund(RefundOutcome outcome) {
        requireNotComplete();
        refund = new Refund(rentalPayment().tender(), refundTotal(), outcome.state(), outcome.reference());
        return refund;
    }

    /**
     * Contract 28, completion: the returned line is closed, the rental is closed when no open line is left (refund
     * pending for a PENDING card refund), the item is available again or under maintenance, and the record for the
     * Accounting System is created.
     */
    public AccountingRecord complete() {
        requireNotComplete();
        refundTotal();
        if (amountDue.isNegative() || (!amountDue.equals(Money.ZERO) && getPayment() == null)) {
            throw new IllegalStateException("the amount still due must be paid first (7b)");
        }
        line.close();
        if (!rental.hasOpenLine()) {
            rental.close(refund != null && refund.getState() == RefundState.PENDING);
        }
        line.item().markReturned(condition);
        setSubtotal(lateFee);
        setTax(lateFeeTax);
        setTotal(lateFee.plus(lateFeeTax));
        setComplete(true);
        return createAccountingRecord();
    }

    /** 7b: the amount still due when the late fee and its tax are larger than the deposit; the customer pays only it. */
    @Override
    public Money amountDue() {
        return amountDue;
    }

    /**
     * Contract 4 for 7b: a rental return is paid before it is complete (confirmRentalReturn needs the payment), so
     * it can be paid once the refund is calculated and an amount is still due. No amount due is answered as
     * NOT_COMPLETE (409, system_interfaces.md §3.5).
     */
    @Override
    public PayCheck canBePaid(Money amount, TenderType tender) {
        if (isComplete() || refundTotal == null || amountDue.equals(Money.ZERO)) {
            return PayCheck.NOT_COMPLETE;
        }
        if (getPayment() != null) {
            return PayCheck.ALREADY_PAID;
        }
        if (tender == TenderType.CASH) {
            return amount.minus(amountDue).isNegative() ? PayCheck.WRONG_AMOUNT : PayCheck.OK;
        }
        return amount.equals(amountDue) ? PayCheck.OK : PayCheck.WRONG_AMOUNT;
    }

    @Override
    public Money cashRefunded() {
        if (refund != null && refund.getState() == RefundState.CASH_PAID) {
            return refund.getAmount();
        }
        return Money.ZERO;
    }

    @Override
    protected List<Receipt.Line> receiptLines() {
        List<Receipt.Line> result = new ArrayList<>();
        if (line == null) {
            return result;
        }
        String name = line.item().description().getName() + " " + line.item().getSerialNumber();
        result.add(new Receipt.Line("Deposit " + name, 1, line.deposit(), line.deposit()));
        if (daysLate > 0) {
            result.add(new Receipt.Line("Late fee, days", daysLate, line.feePerDay(), lateFee));
        }
        if (refundTotal != null) {
            result.add(new Receipt.Line("Deposit refunded", 1, refundTotal, refundTotal));
        }
        return result;
    }

    private void requireCondition() {
        if (condition == null) {
            throw new IllegalStateException("the condition of the item is not recorded yet");
        }
    }

    private void requireNotComplete() {
        if (isComplete()) {
            throw new IllegalStateException("the rental return " + transactionID() + " is already complete");
        }
    }
}
