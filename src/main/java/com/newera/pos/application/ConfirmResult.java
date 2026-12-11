package com.newera.pos.application;

import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.domain.payments.RefundState;

/**
 * Answer of confirmReturn (Contract 8, system_interfaces.md §3.3).
 * SAVED: the return is saved with its refund state (CASH_PAID, CARD_REFUNDED or PENDING), the receipt number and the
 * result of the printing; drawerStatus only for a cash refund. NEEDS_APPROVAL: a card refund confirmed as failed, or a
 * check: nothing is paid or saved, the return stays open for approveCashRefund. NO_LINES: the return has no line (409).
 * NOT_APPROVED: answer of approveCashRefund when the store manager or the PIN is not accepted (403, Contract 9).
 */
public record ConfirmResult(Status status, RefundState refund, String reason, String receiptNumber,
                            PrinterStatus printerStatus, DrawerStatus drawerStatus) {

    public enum Status { SAVED, NEEDS_APPROVAL, NO_LINES, NOT_APPROVED }

    public static ConfirmResult saved(RefundState refund, String receiptNumber, PrinterStatus printerStatus,
                                      DrawerStatus drawerStatus) {
        return new ConfirmResult(Status.SAVED, refund, null, receiptNumber, printerStatus, drawerStatus);
    }

    public static ConfirmResult needsApproval(String reason) {
        return new ConfirmResult(Status.NEEDS_APPROVAL, RefundState.NEEDS_APPROVAL, reason, null, null, null);
    }

    public static ConfirmResult notApproved() {
        return new ConfirmResult(Status.NOT_APPROVED, null, null, null, null, null);
    }

    public static ConfirmResult noLines() {
        return new ConfirmResult(Status.NO_LINES, null, null, null, null, null);
    }

    public boolean isSaved() {
        return status == Status.SAVED;
    }
}
