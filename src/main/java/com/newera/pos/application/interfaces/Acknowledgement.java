package com.newera.pos.application.interfaces;

/**
 * Acknowledgement: answer of the Accounting System to {@code send(AccountingRecord)} (system_interfaces.md §4.1, AD-06).
 * RECEIVED with the transaction ID; REJECTED with a reason, when the Accounting System answers but refuses the record
 * (for example a field it cannot read); or NOT_AVAILABLE (timeout, error or connection lost, AD-07).
 * The queue removes the record only after RECEIVED (FR-42, DR-12) and keeps it otherwise (IR-07). The other fields are
 * null when they do not apply.
 */
public record Acknowledgement(Status status, String transactionID, String reason) {

    public enum Status { RECEIVED, REJECTED, NOT_AVAILABLE }

    public static Acknowledgement received(String transactionID) {
        return new Acknowledgement(Status.RECEIVED, transactionID, null);
    }

    public static Acknowledgement rejected(String reason) {
        return new Acknowledgement(Status.REJECTED, null, reason);
    }

    public static Acknowledgement notAvailable() {
        return new Acknowledgement(Status.NOT_AVAILABLE, null, null);
    }
}
