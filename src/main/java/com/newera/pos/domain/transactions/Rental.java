package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.payments.Payment;
import java.math.BigDecimal;
import com.newera.pos.domain.shared.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rental: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class Rental extends Transaction {

    private final LocalDate rentalDate;
    private boolean isPaid;
    private Customer customer;
    private final List<RentalLineItem> lines = new ArrayList<>();
    private boolean closed;
    private boolean refundPending;

    /** Contract 10: a new rental that is not complete; the rental date is the day of dateTime (UTC). */
    public Rental(String id, Instant dateTime) {
        this(id, LocalDate.ofInstant(dateTime, ZoneOffset.UTC), dateTime);
    }

    /** The rental of a day at 00:00 UTC (used by the tests). */
    public Rental(String id, LocalDate rentalDate) {
        this(id, rentalDate, rentalDate.atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    private Rental(String id, LocalDate rentalDate, Instant dateTime) {
        this.rentalDate = rentalDate;
        setReceiptNumber(id);
        setDateTime(dateTime);
        setSubtotal(Money.ZERO);
        setComplete(false);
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
        RentalLineItem line = new RentalLineItem(item, rentalDate, transactionID(), lines.size() + 1);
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

    /** Payment done: every item is rented out (BR-11), as reduceStock() for a sale. */
    public void setItemsRented() {
        for (RentalLineItem l : lines) {
            l.item().markRented();
        }
    }

    @Override
    protected void paid() {
        isPaid = true;
    }

    /** Receipt lines (FR-39): each item with its serial number, period and due date, then the deposit (not taxed). */
    @Override
    protected List<Receipt.Line> receiptLines() {
        List<Receipt.Line> result = new ArrayList<>();
        for (RentalLineItem l : lines) {
            RentalData data = l.item().description().rentalData();
            result.add(new Receipt.Line(data.name() + " (serial " + l.item().getSerialNumber() + "), "
                    + l.rentalPeriodDays() + " d, due " + l.dueDate(), 1, l.rentalFee(), l.rentalFee()));
        }
        Money deposit = totalDeposit();
        result.add(new Receipt.Line("Deposit (not taxed)", 1, deposit, deposit));
        return result;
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

    /** UC5 5b: the open line of the rental; SEVERAL when more than one item is still out. */
    public OpenLineResult openLine() {
        List<RentalLineItem> open = lines.stream().filter(l -> !l.isClosed()).toList();
        if (closed || open.isEmpty()) {
            return OpenLineResult.none();
        }
        return open.size() == 1 ? OpenLineResult.line(open.get(0)) : OpenLineResult.several();
    }

    /** UC5 Contract 23: the code is the receipt number of this rental or the serial number of one of its items. */
    public OpenLineResult openLineFor(String code) {
        if (code.equals(transactionID())) {
            return openLine();
        }
        return lines.stream()
                .filter(l -> !l.isClosed() && l.item().getSerialNumber().equals(code))
                .findFirst()
                .map(OpenLineResult::line)
                .orElse(OpenLineResult.none());
    }

    public boolean hasOpenLine() {
        return lines.stream().anyMatch(l -> !l.isClosed());
    }

    /** The payment of the rental: a refund of the deposit uses its tender (BR-08). */
    public Payment payment() {
        return getPayment();
    }

    public boolean isClosed() {
        return closed;
    }

    /** Closed, refund pending: a card refund of the deposit has no confirmed result yet (FR-77, Contract 30). */
    public boolean isRefundPending() {
        return refundPending;
    }

    /** Contract 28: the last open line was returned; "Closed" or "Closed, refund pending" (state diagram 7.2). */
    public void close(boolean refundPending) {
        this.closed = true;
        this.refundPending = refundPending;
    }
}
