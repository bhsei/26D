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
    private Employee approvedBy;
    private String approvalReason;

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

    /** The store manager who approved the cash refund, or null (refund_status.approved_by, Contract 9). */
    public Employee getApprovedBy() {
        return approvedBy;
    }

    /** The reason of the approval, or null (refund_status.approval_reason, Contract 9). */
    public String getApprovalReason() {
        return approvalReason;
    }

    /**
     * Contract 9: a store manager approves a cash refund of a refund that waits for approval (a card refund that was
     * declined, or a check, 9b2a, 9c). The refund becomes CASH_PAID with the manager and the reason; the amount and
     * the tender of the original payment do not change.
     */
    public void approve(Employee manager, String reason) {
        if (state != RefundState.NEEDS_APPROVAL) {
            throw new IllegalStateException("this refund does not need an approval");
        }
        if (manager == null || !manager.isStoreManager()) {
            throw new IllegalArgumentException("only an active store manager can approve a cash refund (FR-25)");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("the approval of a cash refund needs a reason");
        }
        this.state = RefundState.CASH_PAID;
        this.approvedBy = manager;
        this.approvalReason = reason;
    }
}
