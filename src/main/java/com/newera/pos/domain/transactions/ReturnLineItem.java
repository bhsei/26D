package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.shared.Money;

/**
 * ReturnLineItem: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class ReturnLineItem {

    private int quantity;
    private ItemCondition condition;
    private Money refundAmount;

    public Money refundValue() {
        throw new UnsupportedOperationException("TODO: ReturnLineItem.refundValue");
    }

    public void restock() {
        throw new UnsupportedOperationException("TODO: ReturnLineItem.restock");
    }
}
