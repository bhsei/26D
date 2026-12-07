package com.newera.pos.domain.payments;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;

/**
 * Refund: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class Refund {

    private Money amount;
    private TenderType tender;
    private String reference;
    private RefundState state;

    public void setState(RefundState state, String reference) {
        throw new UnsupportedOperationException("TODO: Refund.setState");
    }

    public void approve(Employee manager, String reason) {
        throw new UnsupportedOperationException("TODO: Refund.approve");
    }
}
