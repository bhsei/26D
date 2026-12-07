package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.payments.Payment;
import java.math.BigDecimal;
import com.newera.pos.domain.shared.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rental: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class Rental extends Transaction {

    private final String transactionID;
    private LocalDate rentalDate;
    private boolean isPaid;
    private Customer customer;
    private final List<RentalLineItem> lines = new ArrayList<>();

    public Rental(String transactionID, LocalDate rentalDate) {
        this.transactionID = transactionID;
        this.rentalDate = rentalDate;
    }

    public String transactionID() {
        return transactionID;
    }

    public LocalDate rentalDate() {
        return rentalDate;
    }

    public boolean isPaid() {
        return isPaid;
    }

    public Customer customer() {
        return customer;
    }

    public List<RentalLineItem> lines() {
        return Collections.unmodifiableList(lines);
    }

    /** Adds a line for the item; the period is chosen afterwards with setPeriod. */
    public RentalLineItem addLine(Item item) {
        RentalLineItem line = new RentalLineItem(item, rentalDate);
        lines.add(line);
        return line;
    }

    public boolean hasItem(String serialNumber) {
        return lines.stream().anyMatch(l -> l.item().getSerialNumber().equals(serialNumber));
    }

    /** lineNumber starts at 1. A wrong line number or period gives invalid terms. */
    public LineTerms setPeriod(int lineNumber, int days) {
        if (lineNumber < 1 || lineNumber > lines.size()) {
            return LineTerms.invalid();
        }
        return lines.get(lineNumber - 1).setPeriod(days);
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public Customer registerNewCustomer(String customerID) {
        this.customer = new Customer(customerID);
        return customer;
    }

    /** True when a line of this rental is still open after its due date. */
    public boolean hasOverdueLine(LocalDate today) {
        return lines.stream().anyMatch(l -> l.isOverdue(today));
    }

    /** The lines for the tax calculator: product and rental fee (deposit not taxed, BR-10). */
    public List<TaxLine> taxLines() {
        List<TaxLine> result = new ArrayList<>();
        for (RentalLineItem l : lines) {
            result.add(new TaxLine(l.item().description().rentalData().itemID(), l.rentalFee()));
        }
        return result;
    }

    public void setTax(List<LineTax> taxPerLine) {
        Money sum = Money.ZERO;
        for (LineTax lt : taxPerLine) {
            sum = sum.plus(lt.tax());
        }
        setTax(sum);
        setTaxToBeCorrected(false);
    }

    /** The tax calculator is not available: the default rate is used and the tax is marked to be corrected. */
    public void applyDefaultTaxRate(BigDecimal rate) {
        setTax(totalFee().times(rate));
        setTaxToBeCorrected(true);
    }

    /** Fixes the totals: total = fee + tax + deposit. */
    public RentalTotals complete() {
        if (lines.isEmpty() || lines.stream().anyMatch(l -> !l.hasPeriod())) {
            throw new IllegalStateException("Every line needs a rental period before the rental ends");
        }
        Money fee = totalFee();
        Money deposit = totalDeposit();
        setSubtotal(fee);
        setTotal(fee.plus(getTax()).plus(deposit));
        setComplete(true);
        return new RentalTotals(fee, getTax(), deposit, getTotal(), isTaxToBeCorrected());
    }

    /** Payment done: the items are rented out and the rental is paid. */
    public void setItemsRented() {
        for (RentalLineItem l : lines) {
            l.item().markRented();
        }
        isPaid = true;
    }

    private Money totalFee() {
        Money sum = Money.ZERO;
        for (RentalLineItem l : lines) {
            sum = sum.plus(l.rentalFee());
        }
        return sum;
    }

    private Money totalDeposit() {
        Money sum = Money.ZERO;
        for (RentalLineItem l : lines) {
            sum = sum.plus(l.deposit());
        }
        return sum;
    }

    public OpenLineResult openLine() {
        throw new UnsupportedOperationException("TODO: Rental.openLine");
    }

    public OpenLineResult openLineFor(String code) {
        throw new UnsupportedOperationException("TODO: Rental.openLineFor");
    }

    public boolean hasOpenLine() {
        throw new UnsupportedOperationException("TODO: Rental.hasOpenLine");
    }

    public Payment payment() {
        throw new UnsupportedOperationException("TODO: Rental.payment");
    }

    public void close(boolean refundPending) {
        throw new UnsupportedOperationException("TODO: Rental.close");
    }
}
