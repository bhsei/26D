package com.newera.pos.application.interfaces;

/**
 * PaymentResult: answer of the Payment Service (system_interfaces.md §4.1).
 * APPROVED, DECLINED, PROCESSING (only for refundStatus: the refund is not finished or its result is not known)
 * or NOT_AVAILABLE (timeout, error or connection lost). The other fields are null when they do not apply.
 */
public record PaymentResult(Status status, String authorizationCode, String paymentReference, String last4, String reason) {

    public enum Status { APPROVED, DECLINED, PROCESSING, NOT_AVAILABLE }

    public static PaymentResult approved(String authorizationCode, String paymentReference, String last4) {
        return new PaymentResult(Status.APPROVED, authorizationCode, paymentReference, last4, null);
    }

    public static PaymentResult declined(String reason) {
        return new PaymentResult(Status.DECLINED, null, null, null, reason);
    }

    public static PaymentResult processing() {
        return new PaymentResult(Status.PROCESSING, null, null, null, null);
    }

    public static PaymentResult notAvailable(String reason) {
        return new PaymentResult(Status.NOT_AVAILABLE, null, null, null, reason);
    }
}
