package com.newera.pos.application;

import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.shared.Money;

/**
 * PaymentOutcome: answer of {@code PaymentMethod.pay} and of {@code makePayment} (Contract 4, system_interfaces.md §3.2).
 * APPROVED (change due and drawer status for cash, last 4 digits and authorization code for a card or check; the
 * handler adds the receipt number and the printer status), DECLINED (reason), NOT_AVAILABLE (retry allowed),
 * CARD_NOT_READ (9b1a), or REFUSED when the transaction cannot be paid (409 or 422, see {@link #check()}).
 * Never the card number or the card token (NFR-11).
 */
public record PaymentOutcome(Status status, PayCheck check, String reason, Money changeDue, DrawerStatus drawerStatus,
                             String last4, String authorizationCode, String receiptNumber,
                             PrinterStatus printerStatus) {

    public enum Status { APPROVED, DECLINED, NOT_AVAILABLE, CARD_NOT_READ, REFUSED }

    public static PaymentOutcome cashApproved(Money changeDue, DrawerStatus drawerStatus) {
        return new PaymentOutcome(Status.APPROVED, PayCheck.OK, null, changeDue, drawerStatus, null, null, null, null);
    }

    public static PaymentOutcome approved(String last4, String authorizationCode) {
        return new PaymentOutcome(Status.APPROVED, PayCheck.OK, null, null, null, last4, authorizationCode, null, null);
    }

    public static PaymentOutcome declined(String reason) {
        return new PaymentOutcome(Status.DECLINED, PayCheck.OK, reason, null, null, null, null, null, null);
    }

    public static PaymentOutcome notAvailable() {
        return new PaymentOutcome(Status.NOT_AVAILABLE, PayCheck.OK, null, null, null, null, null, null, null);
    }

    public static PaymentOutcome cardNotRead() {
        return new PaymentOutcome(Status.CARD_NOT_READ, PayCheck.OK, null, null, null, null, null, null, null);
    }

    /** The transaction cannot be paid: not ended or already paid (409), wrong amount (422). */
    public static PaymentOutcome refused(PayCheck check) {
        return new PaymentOutcome(Status.REFUSED, check, null, null, null, null, null, null, null);
    }

    public boolean isApproved() {
        return status == Status.APPROVED;
    }

    /** The transaction was saved: the receipt number and the result of the printing are added. */
    public PaymentOutcome withReceipt(String receiptNumber, PrinterStatus printerStatus) {
        return new PaymentOutcome(status, check, reason, changeDue, drawerStatus, last4, authorizationCode,
                receiptNumber, printerStatus);
    }
}
