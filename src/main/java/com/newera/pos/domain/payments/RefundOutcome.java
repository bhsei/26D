package com.newera.pos.domain.payments;

/**
 * RefundOutcome: the answer of {@code PaymentMethod.refund} (design sequence diagram confirmReturn, AD-08).
 * CASH_PAID: the cash was given (drawerOpened tells if the drawer opened or must be opened with the key, IR-14).
 * CARD_REFUNDED: the Payment Service approved the refund (reference). NEEDS_APPROVAL: a card refund confirmed as
 * failed (reason), or a check: cash only with a store manager (FR-25). PENDING: the result is not known, nothing is paid.
 * Never the card number or the card token (NFR-11).
 *
 * @param drawerOpened null when no cash drawer was used
 */
public record RefundOutcome(RefundState state, String reference, String reason, Boolean drawerOpened) {

    public static RefundOutcome cashPaid(boolean drawerOpened) {
        return new RefundOutcome(RefundState.CASH_PAID, null, null, drawerOpened);
    }

    public static RefundOutcome cardRefunded(String reference) {
        return new RefundOutcome(RefundState.CARD_REFUNDED, reference, null, null);
    }

    public static RefundOutcome needsApproval(String reason) {
        return new RefundOutcome(RefundState.NEEDS_APPROVAL, null, reason, null);
    }

    public static RefundOutcome pending() {
        return new RefundOutcome(RefundState.PENDING, null, null, null);
    }

    /** The refund is settled, or waits for an answer of the Payment Service: the return can be saved. */
    public boolean canBeSaved() {
        return state != RefundState.NEEDS_APPROVAL;
    }
}
