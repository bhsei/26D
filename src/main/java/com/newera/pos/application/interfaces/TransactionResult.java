package com.newera.pos.application.interfaces;

import com.newera.pos.domain.transactions.Transaction;

/**
 * Answer of StoreDatabaseSync.findTransaction (UC2 step 4, FR-21): a transaction made at another register,
 * NOT_FOUND, or NOT_AVAILABLE when the store database does not answer.
 */
public record TransactionResult(Status status, Transaction transaction) {

    public enum Status { FOUND, NOT_FOUND, NOT_AVAILABLE }

    public static TransactionResult found(Transaction transaction) {
        return new TransactionResult(Status.FOUND, transaction);
    }

    public static TransactionResult notFound() {
        return new TransactionResult(Status.NOT_FOUND, null);
    }

    public static TransactionResult notAvailable() {
        return new TransactionResult(Status.NOT_AVAILABLE, null);
    }
}
