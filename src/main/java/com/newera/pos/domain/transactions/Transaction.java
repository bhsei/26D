package com.newera.pos.domain.transactions;

import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * Transaction: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public abstract class Transaction {

    private String receiptNumber;
    private Instant dateTime;
    private Money subtotal;
    private Money tax;
    private Money total;
    private boolean isComplete;
    private boolean taxToBeCorrected;

    public String getReceiptNumber() {
        return receiptNumber;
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

    public boolean isComplete() {
        return isComplete;
    }

    public boolean isTaxToBeCorrected() {
        return taxToBeCorrected;
    }

    protected void setReceiptNumber(String receiptNumber) {
        this.receiptNumber = receiptNumber;
    }

    protected void setSubtotal(Money subtotal) {
        this.subtotal = subtotal;
    }

    protected void setTax(Money tax) {
        this.tax = tax;
    }

    protected void setTotal(Money total) {
        this.total = total;
    }

    protected void setComplete(boolean complete) {
        this.isComplete = complete;
    }

    protected void setTaxToBeCorrected(boolean taxToBeCorrected) {
        this.taxToBeCorrected = taxToBeCorrected;
    }

    public PayCheck canBePaid(Money amount, TenderType tender) {
        throw new UnsupportedOperationException("TODO: Transaction.canBePaid");
    }

    public void setPayment(Payment p) {
        throw new UnsupportedOperationException("TODO: Transaction.setPayment");
    }

    public AccountingRecord createAccountingRecord() {
        throw new UnsupportedOperationException("TODO: Transaction.createAccountingRecord");
    }

    public Receipt getReceipt() {
        throw new UnsupportedOperationException("TODO: Transaction.getReceipt");
    }

    public Money cashReceived() {
        throw new UnsupportedOperationException("TODO: Transaction.cashReceived");
    }

    public Money cashRefunded() {
        throw new UnsupportedOperationException("TODO: Transaction.cashRefunded");
    }
}
