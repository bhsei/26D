package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.Refund;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.shared.Money;
import java.util.Map;

/**
 * Return: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class Return extends Transaction {

    private Money refundTotal;
    private Map<Integer, Integer> returnedQuantities;
    private final String transactionID;

    /** A new return of the session; nothing is saved before it is confirmed (Contract 5). */
    public Return(String transactionID) {
        this.transactionID = transactionID;
    }

    public String transactionID() {
        return transactionID;
    }

    public void setSale(Sale sale, Map<Integer, Integer> returnedQuantities) {
        throw new UnsupportedOperationException("TODO: Return.setSale");
    }

    public ReturnLineItem addLineItem(String itemID, int quantity, ItemCondition condition) {
        throw new UnsupportedOperationException("TODO: Return.addLineItem");
    }

    public Money removeLineItem(int lineNumber) {
        throw new UnsupportedOperationException("TODO: Return.removeLineItem");
    }

    public Money refundTotal() {
        throw new UnsupportedOperationException("TODO: Return.refundTotal");
    }

    public Payment originalPayment() {
        throw new UnsupportedOperationException("TODO: Return.originalPayment");
    }

    public Refund refund() {
        throw new UnsupportedOperationException("TODO: Return.refund");
    }

    public Refund addRefund(RefundOutcome outcome) {
        throw new UnsupportedOperationException("TODO: Return.addRefund");
    }

    public AccountingRecord complete() {
        throw new UnsupportedOperationException("TODO: Return.complete");
    }
}
