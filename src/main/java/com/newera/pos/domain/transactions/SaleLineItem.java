package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;

/**
 * SaleLineItem: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class SaleLineItem {

    private int quantity;
    private Money unitPrice;

    public Money getSubtotal() {
        throw new UnsupportedOperationException("TODO: SaleLineItem.getSubtotal");
    }

    public Money refundValue(int quantity) {
        throw new UnsupportedOperationException("TODO: SaleLineItem.refundValue");
    }
}
