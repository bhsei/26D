package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.Refund;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.shared.Money;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Return: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class Return extends Transaction {

    /** Why a line was not added (design sequence diagram enterReturnItem, ext. 6a). */
    public enum Reason { NOT_IN_SALE, QUANTITY_TOO_LARGE }

    /** The item cannot be returned in this quantity: nothing was added. */
    public static class LineRejected extends RuntimeException {
        private final Reason reason;
        private final int quantityLeft;

        LineRejected(Reason reason, int quantityLeft) {
            super(reason.name());
            this.reason = reason;
            this.quantityLeft = quantityLeft;
        }

        public Reason reason() {
            return reason;
        }

        /** The quantity that can still be returned, for QUANTITY_TOO_LARGE. */
        public int quantityLeft() {
            return quantityLeft;
        }
    }

    private Money refundTotal = Money.ZERO;
    private Map<Integer, Integer> returnedQuantities = Map.of();
    private Sale sale;
    private final List<ReturnLineItem> lines = new ArrayList<>();
    private int lastLineNumber;
    private Refund refund;

    /** A new return of the session, not complete; nothing is saved before it is confirmed (Contract 5). */
    public Return(String transactionID) {
        setReceiptNumber(transactionID);
    }

    public Sale sale() {
        return sale;
    }

    public List<ReturnLineItem> lines() {
        return Collections.unmodifiableList(lines);
    }

    /**
     * Contract 6: the original sale, with the quantity already returned of each of its lines (by line number),
     * at this register and at the other registers.
     */
    public void setSale(Sale sale, Map<Integer, Integer> returnedQuantities) {
        this.sale = Objects.requireNonNull(sale, "sale");
        this.returnedQuantities = Map.copyOf(returnedQuantities);
    }

    /**
     * Contract 7. Information Expert: the return knows what is left to return of a sale line.
     * The item must be in the sale (the first line with this item) and the quantity must not be larger than the
     * quantity bought, minus what was already returned, minus what is already in this return.
     *
     * @throws LineRejected NOT_IN_SALE or QUANTITY_TOO_LARGE (with the quantity left)
     */
    public ReturnLineItem addLineItem(String itemID, int quantity, ItemCondition condition) {
        requireSale();
        if (quantity <= 0) {
            throw new IllegalArgumentException("the quantity must be a whole number larger than 0");
        }
        SaleLineItem saleLine = sale.findLine(itemID);
        if (saleLine == null) {
            throw new LineRejected(Reason.NOT_IN_SALE, 0);
        }
        int left = quantityLeft(saleLine);
        if (quantity > left) {
            throw new LineRejected(Reason.QUANTITY_TOO_LARGE, left);
        }
        ReturnLineItem line = new ReturnLineItem(saleLine, quantity, condition);
        line.setLineNumber(++lastLineNumber);
        lines.add(line);
        refundTotal = refundTotal.plus(line.refundValue());
        return line;
    }

    /** What can still be returned of this sale line: bought, minus already returned, minus entered in this return. */
    public int quantityLeft(SaleLineItem saleLine) {
        int entered = lines.stream().filter(l -> l.getSaleLine() == saleLine).mapToInt(ReturnLineItem::getQuantity).sum();
        return saleLine.getQuantity() - returnedQuantities.getOrDefault(saleLine.getLineNumber(), 0) - entered;
    }

    /** Contract 37: the line is removed; answers the new refund total. */
    public Money removeLineItem(int lineNumber) {
        ReturnLineItem line = lines.stream().filter(l -> l.getLineNumber() == lineNumber).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no return line " + lineNumber));
        lines.remove(line);
        refundTotal = refundTotal.minus(line.refundValue());
        return refundTotal;
    }

    public Money refundTotal() {
        return refundTotal;
    }

    /** The payment of the original sale, or null when the sale has none. */
    public Payment originalPayment() {
        requireSale();
        return sale.getPayment();
    }

    private void requireSale() {
        if (sale == null) {
            throw new IllegalStateException("the original sale is not known: findSale comes first");
        }
    }

    /** The refund of this return, or null before confirmReturn. */
    public Refund refund() {
        return refund;
    }

    /**
     * Creator: the return records its refund, in the tender of the original payment (Contract 8). A new call replaces
     * the refund (a confirmation that needed an approval is made again).
     */
    public Refund addRefund(RefundOutcome outcome) {
        Payment original = originalPayment();
        if (original == null) {
            throw new IllegalStateException("the original sale has no payment");
        }
        refund = new Refund(original.tender(), refundTotal, outcome.state(), outcome.reference());
        return refund;
    }

    /** The date and time of the return, set when it is confirmed. */
    @Override
    public void setDateTime(Instant dateTime) {
        super.setDateTime(dateTime);
    }

    /**
     * Contract 8: the return is complete. The resellable items go back to stock, the totals are the sums of the
     * lines (price, tax and refund as in the sale), and the record for the Accounting System is created.
     */
    public AccountingRecord complete() {
        if (lines.isEmpty()) {
            throw new IllegalStateException("a return needs at least one line");
        }
        Money price = Money.ZERO;
        Money tax = Money.ZERO;
        for (ReturnLineItem l : lines) {
            l.restock();
            price = price.plus(l.refundPrice());
            tax = tax.plus(l.refundTax());
        }
        setSubtotal(price);
        setTax(tax);
        setTotal(refundTotal);
        setTaxToBeCorrected(sale.isTaxToBeCorrected());
        setComplete(true);
        return createAccountingRecord();
    }

    /** The record of a return: the tender is the one of the refund (the return has no payment). */
    @Override
    public AccountingRecord createAccountingRecord() {
        return new AccountingRecord(transactionID(), transactionType(), getDateTime(), getSubtotal(), getTax(),
                getTotal(), isTaxToBeCorrected(), refund == null ? null : refund.getTender(), null);
    }

    /** The cash given back from the drawer: the refund when it was paid in cash. */
    @Override
    public Money cashRefunded() {
        return refund != null && refund.getState() == RefundState.CASH_PAID ? refund.getAmount() : Money.ZERO;
    }

    @Override
    protected String originalReceiptNumber() {
        return sale == null ? null : sale.getReceiptNumber();
    }

    @Override
    protected List<Receipt.Line> receiptLines() {
        List<Receipt.Line> result = new ArrayList<>();
        for (ReturnLineItem l : lines) {
            SaleLineItem sl = l.getSaleLine();
            result.add(new Receipt.Line(sl.getProduct().getName(), l.getQuantity(), sl.getUnitPrice(),
                    l.refundPrice()));
        }
        return result;
    }
}
