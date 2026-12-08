package com.newera.pos.application.interfaces;

import java.time.Instant;

/**
 * QueueStatus: state of the Accounting queue for the store manager (FR-76).
 *
 * @param waiting              number of records in the queue (the ones waiting and a refused one)
 * @param oldestQueuedAt       when the first record was queued; null when the queue is empty
 * @param firstRejected        true when the first record was refused by the Accounting System: it blocks the others
 *                             until a store manager corrects and resends it (IR-07)
 * @param rejectedReason       reason of the refusal; null when the first record is not refused
 * @param firstTransactionID   transaction ID of the first record; null when the queue is empty
 */
public record QueueStatus(int waiting, Instant oldestQueuedAt, boolean firstRejected, String rejectedReason,
                          String firstTransactionID) {
}
