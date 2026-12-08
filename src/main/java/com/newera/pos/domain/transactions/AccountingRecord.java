package com.newera.pos.domain.transactions;

import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * AccountingRecord: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * The record of a completed transaction for the Accounting System (external_interfaces.md §3.3, IR-06). It is
 * created by the transaction and saved in the AccountingQueue with the transaction (AD-06); it waits there until
 * the Accounting System answers RECEIVED (DR-12).
 */
public class AccountingRecord {

    private String transactionID;
    private RecordStatus status;
    private Instant queuedAt;
    private Instant sentAt;
    private final String type;
    private final Instant dateTime;
    private final Money subtotal;
    private final Money tax;
    private final Money total;
    private final boolean taxToBeCorrected;
    private final TenderType tender;
    private final String authorizationCode;

    public AccountingRecord(String transactionID, String type, Instant dateTime, Money subtotal, Money tax,
                            Money total, boolean taxToBeCorrected, TenderType tender, String authorizationCode) {
        this.transactionID = transactionID;
        this.type = type;
        this.dateTime = dateTime;
        this.subtotal = subtotal;
        this.tax = tax;
        this.total = total;
        this.taxToBeCorrected = taxToBeCorrected;
        this.tender = tender;
        this.authorizationCode = authorizationCode;
        this.status = RecordStatus.WAITING;
    }

    public String getTransactionID() {
        return transactionID;
    }

    public RecordStatus getStatus() {
        return status;
    }

    public Instant getQueuedAt() {
        return queuedAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public String getType() {
        return type;
    }

    public Instant getDateTime() {
        return dateTime;
    }

    public Money getSubtotal() {
        return subtotal;
    }

    public Money getTax() {
        return tax;
    }

    public Money getTotal() {
        return total;
    }

    /** The mark "tax to be corrected" when the default tax rate was used (IR-05). */
    public boolean isTaxToBeCorrected() {
        return taxToBeCorrected;
    }

    public TenderType getTender() {
        return tender;
    }

    public String getAuthorizationCode() {
        return authorizationCode;
    }

    /** The queue sets the time when the record is put in it (AD-06). */
    public void setQueuedAt(Instant queuedAt) {
        this.queuedAt = queuedAt;
    }

    /** The Accounting System refused the record: it stays first in the queue (AD-06, M-06). */
    public void markRejected() {
        this.status = RecordStatus.REJECTED;
    }

    public void markSent(Instant sentAt) {
        this.sentAt = sentAt;
    }
}
