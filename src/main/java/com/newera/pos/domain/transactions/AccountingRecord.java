package com.newera.pos.domain.transactions;

import java.time.Instant;

/**
 * AccountingRecord: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class AccountingRecord {

    private String transactionID;
    private RecordStatus status;
    private Instant queuedAt;
    private Instant sentAt;
}
