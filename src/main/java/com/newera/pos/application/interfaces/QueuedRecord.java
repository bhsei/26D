package com.newera.pos.application.interfaces;

import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.RecordStatus;
import java.time.Instant;

/**
 * QueuedRecord: the first row of the Accounting queue (AD-06). It stays in the queue until the Accounting System
 * answers RECEIVED.
 *
 * @param seq            sequence number, the order of the queue
 * @param record         the Accounting record
 * @param attempts       number of attempts to send it
 * @param lastAttemptAt  time of the last attempt; null before the first one
 * @param status         WAITING, or REJECTED when the Accounting System refused it
 * @param rejectedReason reason of the last refusal; null when it was not refused
 */
public record QueuedRecord(long seq, AccountingRecord record, int attempts, Instant lastAttemptAt,
                           RecordStatus status, String rejectedReason) {
}
