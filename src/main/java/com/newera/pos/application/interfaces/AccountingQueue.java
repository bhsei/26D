package com.newera.pos.application.interfaces;

import com.newera.pos.domain.transactions.AccountingRecord;
import java.util.Optional;

/**
 * AccountingQueue: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface AccountingQueue {

    void add(AccountingRecord record);

    Optional<QueuedRecord> takeFirst();

    void delete(long seq);

    void markFailedAttempt(long seq, String rejectedReason);

    void resend(String transactionID, String managerID, String reason);

    QueueStatus status();
}
