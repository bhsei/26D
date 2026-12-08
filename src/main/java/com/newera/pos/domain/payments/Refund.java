package com.newera.pos.domain.payments;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import java.util.Objects;

/**
 * Refund: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * The refund of a return: the amount, the tender of the original payment, the state and the reference of the
 * Payment Service for a card refund. The row of the refund is written once: a later change of state (status check,
 * approval of a cash refund) is a new row of refund_status, not a change of the refund (Contract 9, review #71 F-1).
 */
public class Refund {

    private final Money amount;
    private final TenderType tender;
    private String reference;
    private RefundState state;

    public Refund(TenderType tender, Money amount, RefundState state, String reference) {
        this.tender = Objects.requireNonNull(tender, "tender");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.state = Objects.requireNonNull(state, "state");
        this.reference = reference;
    }

    public Money getAmount() {
        return amount;
    }

    public TenderType getTender() {
        return tender;
    }

    public String getReference() {
        return reference;
    }

    public RefundState getState() {
        return state;
    }

    public void setState(RefundState state, String reference) {
        this.state = Objects.requireNonNull(state, "state");
        this.reference = reference;
    }

    public void approve(Employee manager, String reason) {
        throw new UnsupportedOperationException("TODO: Refund.approve");
    }
}
