package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Sale: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * UC1 Process Sale, contracts 1 to 4 and 31 to 33 (dsd_uc1_*.puml). The sale creates its lines (composition) and
 * knows its subtotal, tax and total (Information Expert). Line numbers start at 1 and do not change when a line is
 * removed (data model: sale_line.line_no).
 */
public class Sale extends Transaction {

    private boolean isPaid;
    private final List<SaleLineItem> lines = new ArrayList<>();
    private int lastLineNumber;

    /** Contract 1: a new sale that is not complete, with a subtotal of 0. */
    public Sale(String id, Instant dateTime) {
        setReceiptNumber(id);
        setDateTime(dateTime);
        setSubtotal(Money.ZERO);
        setComplete(false);
    }

    public boolean isPaid() {
        return isPaid;
    }

    public List<SaleLineItem> lines() {
        return Collections.unmodifiableList(lines);
    }

    /** Contract 2: a new line with the price of the product; the subtotal is updated. */
    public SaleLineItem addLineItem(ProductDescription pd, int quantity) {
        requireNotEnded();
        if (quantity <= 0) {
            throw new IllegalArgumentException("the quantity must be a whole number larger than 0");
        }
        SaleLineItem line = new SaleLineItem(++lastLineNumber, pd, quantity);
        lines.add(line);
        updateSubtotal();
        return line;
    }

    /** The line with this number, if the sale has it. */
    public Optional<SaleLineItem> line(int lineNumber) {
        return lines.stream().filter(l -> l.getLineNumber() == lineNumber).findFirst();
    }

    /** Contract 32: the line is removed and the subtotal is updated; the stock does not change. */
    public Money removeLineItem(int lineNumber) {
        requireNotEnded();
        SaleLineItem line = line(lineNumber)
                .orElseThrow(() -> new IllegalArgumentException("the sale has no line " + lineNumber));
        lines.remove(line);
        updateSubtotal();
        return getSubtotal();
    }

    /** Contract 31: the store manager approved a new unit price for the line; the subtotal is updated. */
    public SaleLineItem overridePrice(int lineNumber, Money newPrice, Employee manager) {
        requireNotEnded();
        if (newPrice.isNegative()) {
            throw new IllegalArgumentException("the price cannot be negative");
        }
        SaleLineItem line = line(lineNumber)
                .orElseThrow(() -> new IllegalArgumentException("the sale has no line " + lineNumber));
        line.overridePrice(newPrice, manager);
        updateSubtotal();
        return line;
    }

    /** UC2: the first line of this sale with the item, or null. */
    public SaleLineItem findLine(String itemID) {
        return lines.stream().filter(l -> l.getProduct().getItemID().equals(itemID)).findFirst().orElse(null);
    }

    /** The refund period of BR-07, in days. A sale made exactly this many days ago can still be returned. */
    public static final int REFUND_PERIOD_DAYS = 30;

    /** UC2 (5a): the sale knows its date; it can be returned for 30 days (BR-07). */
    public boolean isWithinRefundPeriod(LocalDate today) {
        LocalDate saleDate = getDateTime().atZone(ZoneId.systemDefault()).toLocalDate();
        return !saleDate.plusDays(REFUND_PERIOD_DAYS).isBefore(today);
    }

    public boolean hasLines() {
        return !lines.isEmpty();
    }

    /** dsd_uc1_endSale: the lines for the Tax Calculator, in the order of the sale (system_interfaces.md §4.1). */
    public TaxRequest toTaxRequest() {
        List<TaxRequest.Line> taxLines = new ArrayList<>();
        for (SaleLineItem l : lines) {
            taxLines.add(new TaxRequest.Line(l.getProduct().getItemID(), l.getQuantity(), l.getSubtotal()));
        }
        return new TaxRequest(transactionID(), TaxRequest.Type.SALE, LocalDate.ofInstant(getDateTime(), ZoneOffset.UTC),
                taxLines);
    }

    /**
     * The tax of each line, as answered by the Tax Calculator. The line number of a LineTax is the position of the
     * line in the TaxRequest (1 = first line), which is not always its sale line number after a removal.
     */
    public void setTax(List<LineTax> taxPerLine) {
        requireNotEnded();
        if (taxPerLine.size() != lines.size()) {
            throw new IllegalArgumentException("one tax per line is needed");
        }
        for (LineTax lt : taxPerLine) {
            lines.get(lt.lineNumber() - 1).setTax(lt.tax());
        }
        setTax(sumOfLineTax());
        setTaxToBeCorrected(false);
    }

    /** 7a: the Tax Calculator is not available; the default rate is used per line and the tax is to be corrected. */
    public void applyDefaultTaxRate(BigDecimal rate) {
        requireNotEnded();
        for (SaleLineItem l : lines) {
            l.setTax(l.getSubtotal().times(rate));
        }
        setTax(sumOfLineTax());
        setTaxToBeCorrected(true);
    }

    /** Contract 3: the sale is complete and its total is subtotal + tax. */
    public TotalData complete() {
        if (!hasLines()) {
            throw new IllegalStateException("a sale needs at least one line");
        }
        if (getTax() == null) {
            throw new IllegalStateException("the tax of the sale is not set");
        }
        setTotal(getSubtotal().plus(getTax()));
        setComplete(true);
        return new TotalData(getSubtotal(), getTax(), getTotal(), isTaxToBeCorrected());
    }

    /** Contract 4: each line reduces the stock of its product; a stock below zero is kept for FR-19. */
    public void reduceStock() {
        for (SaleLineItem l : lines) {
            l.reduceStock();
        }
    }

    @Override
    protected void paid() {
        isPaid = true;
    }

    @Override
    protected List<Receipt.Line> receiptLines() {
        List<Receipt.Line> result = new ArrayList<>();
        for (SaleLineItem l : lines) {
            result.add(new Receipt.Line(l.getProduct().getName(), l.getQuantity(), l.getUnitPrice(), l.getSubtotal()));
        }
        return result;
    }

    private void updateSubtotal() {
        Money sum = Money.ZERO;
        for (SaleLineItem l : lines) {
            sum = sum.plus(l.getSubtotal());
        }
        setSubtotal(sum);
    }

    private Money sumOfLineTax() {
        Money sum = Money.ZERO;
        for (SaleLineItem l : lines) {
            sum = sum.plus(l.getTax());
        }
        return sum;
    }

    private void requireNotEnded() {
        if (isComplete()) {
            throw new IllegalStateException("the sale " + transactionID() + " is already ended");
        }
    }
}
