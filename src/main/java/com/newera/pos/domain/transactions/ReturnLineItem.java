package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.shared.Money;
import java.util.Objects;

/**
 * ReturnLineItem: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * One returned item of a sale line: the quantity, its condition and the refund of this line.
 * The refund is the price and the tax charged in the sale (FR-23, Q8), asked to the SaleLineItem
 * (design sequence diagram enterReturnItem, Contract 7).
 */
public class ReturnLineItem {

    private final SaleLineItem saleLine;
    private final int quantity;
    private final ItemCondition condition;
    private final Money refundAmount;
    private int lineNumber;

    public ReturnLineItem(SaleLineItem saleLine, int quantity, ItemCondition condition) {
        this.saleLine = Objects.requireNonNull(saleLine, "saleLine");
        this.condition = Objects.requireNonNull(condition, "condition");
        if (quantity <= 0) {
            throw new IllegalArgumentException("The quantity must be a whole number greater than zero");
        }
        this.quantity = quantity;
        this.refundAmount = saleLine.refundValue(quantity);
    }

    /** The number of the line in the return, starting at 1; set by the Return that creates the line. */
    public int getLineNumber() {
        return lineNumber;
    }

    void setLineNumber(int lineNumber) {
        this.lineNumber = lineNumber;
    }

    public SaleLineItem getSaleLine() {
        return saleLine;
    }

    public int getQuantity() {
        return quantity;
    }

    public ItemCondition getCondition() {
        return condition;
    }

    /** The refund of this line: the price paid for the returned quantity plus the tax charged for it. */
    public Money refundValue() {
        return refundAmount;
    }

    /** RESELLABLE (UNDAMAGED in the domain model) goes back to stock; NOT_RESELLABLE (DAMAGED) does not (FR-23). */
    public boolean isResellable() {
        return condition == ItemCondition.RESELLABLE || condition == ItemCondition.UNDAMAGED;
    }

    public void restock() {
        throw new UnsupportedOperationException("TODO: ReturnLineItem.restock (needs the product of the SaleLineItem)");
    }
}
