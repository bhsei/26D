package com.newera.pos.application.interfaces;

/**
 * The answer of {@code resolveRentalConflict} (AD-05, QA-16): what the store database did, and the card refund that is
 * still to be asked to the Payment Service.
 *
 * @param status     OK, NOT_TO_REVIEW (no unresolved conflict with this ID) or NOT_AVAILABLE
 * @param cardRefund the refund of a rental that was paid by card: its transaction ID is the one of the rental return that
 *                   closed the rental, so every retry asks for the same refund (IR-02); null when there is nothing to ask
 */
public record ConflictResolution(StoreResult status, RefundRequest cardRefund) {

    /** Resolved; {@code cardRefund} is null for a rental paid in cash or by check. */
    public static ConflictResolution resolved(RefundRequest cardRefund) {
        return new ConflictResolution(StoreResult.OK, cardRefund);
    }

    /** The conflict was not resolved: NOT_TO_REVIEW or NOT_AVAILABLE. */
    public static ConflictResolution refused(StoreResult status) {
        return new ConflictResolution(status, null);
    }
}
