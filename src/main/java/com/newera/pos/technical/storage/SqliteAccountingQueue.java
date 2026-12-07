package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.QueuedRecord;
import com.newera.pos.domain.transactions.AccountingRecord;
import java.util.Optional;

/**
 * SqliteAccountingQueue: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class SqliteAccountingQueue implements AccountingQueue {

    @Override
    public void add(AccountingRecord record) {
        throw new UnsupportedOperationException("TODO: SqliteAccountingQueue.add");
    }

    @Override
    public Optional<QueuedRecord> takeFirst() {
        throw new UnsupportedOperationException("TODO: SqliteAccountingQueue.takeFirst");
    }

    @Override
    public void delete(long seq) {
        throw new UnsupportedOperationException("TODO: SqliteAccountingQueue.delete");
    }

    @Override
    public void markFailedAttempt(long seq, String rejectedReason) {
        throw new UnsupportedOperationException("TODO: SqliteAccountingQueue.markFailedAttempt");
    }

    @Override
    public void resend(String transactionID, String managerID, String reason) {
        throw new UnsupportedOperationException("TODO: SqliteAccountingQueue.resend");
    }

    @Override
    public QueueStatus status() {
        throw new UnsupportedOperationException("TODO: SqliteAccountingQueue.status");
    }
}
