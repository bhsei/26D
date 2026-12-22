package com.newera.pos.domain.transactions;

import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.CheckPayment;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import java.time.Instant;
import java.util.List;

/**
 * Transaction: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Common part of a sale, return, rental and rental return: totals, the one payment (BR-18), the receipt and the
 * Accounting record (UC1, contracts 3 and 4).
 */
public abstract class Transaction {

    private String receiptNumber;
    private Instant dateTime;
    private Money subtotal;
    private Money tax;
    private Money total;
    private boolean isComplete;
    private boolean taxToBeCorrected;
    private Payment payment;

    public String getReceiptNumber() {
        return receiptNumber;
    }

    /** The transaction ID is the receipt number (data model: pos_transaction.transaction_id). */
    public String transactionID() {
        return receiptNumber;
    }

    public Instant getDateTime() {
        return dateTime;
    }

    /** The payment of the transaction, or null while it is not paid (BR-18: one payment). */
    public Payment getPayment() {
        return payment;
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

    protected void setDateTime(Instant dateTime) {
        this.dateTime = dateTime;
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

    /**
     * Contract 4, preconditions: the transaction is complete, has no payment yet (BR-18) and the amount is valid
     * for the tender: cash at least the amount due, card and check exactly the amount due.
     */
    public PayCheck canBePaid(Money amount, TenderType tender) {
        if (!isComplete) {
            return PayCheck.NOT_COMPLETE;
        }
        if (payment != null) {
            return PayCheck.ALREADY_PAID;
        }
        Money due = amountDue();
        if (tender == TenderType.CASH) {
            return amount.minus(due).isNegative() ? PayCheck.WRONG_AMOUNT : PayCheck.OK;
        }
        return amount.equals(due) ? PayCheck.OK : PayCheck.WRONG_AMOUNT;
    }

    /** The amount the customer must pay: the total. A rental return pays only the amount still due (UC5 7b). */
    public Money amountDue() {
        return total;
    }

    /** Contract 4: the payment made by the payment method of the tender (AD-08). */
    public void setPayment(Payment p) {
        if (payment != null) {
            throw new IllegalStateException("the transaction " + receiptNumber + " is already paid (BR-18)");
        }
        this.payment = p;
        paid();
    }

    /** Called when the payment is set; a subclass marks itself as paid. */
    protected void paid() {
    }

    /** The record for the Accounting System, queued when the transaction is saved (IR-06, AD-06). */
    public AccountingRecord createAccountingRecord() {
        return new AccountingRecord(transactionID(), transactionType(), dateTime, subtotal, tax, total,
                taxToBeCorrected, payment == null ? null : payment.tender(), authorizationCode());
    }

    /** SALE, RETURN, RENTAL or RENTAL_RETURN (data model: pos_transaction.type), from the name of the class. */
    public String transactionType() {
        return getClass().getSimpleName().replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase();
    }

    /** The receipt of the transaction (FR-71): the card number is shown only by its last 4 digits. */
    public Receipt getReceipt() {
        Money tendered = null;
        Money change = null;
        String last4 = null;
        if (payment instanceof CashPayment cash) {
            tendered = cash.getAmountTendered();
            change = cash.getChangeDue();
        } else if (payment instanceof CreditCardPayment card) {
            last4 = card.getLast4();
        }
        return new Receipt(receiptNumber, transactionType(), dateTime, receiptLines(), subtotal, tax, total,
                taxToBeCorrected, payment == null ? null : payment.tender(), tendered, change, last4,
                authorizationCode(), originalReceiptNumber());
    }

    /** The receipt number of the sale that this transaction refunds (FR-29); only a return has one. */
    protected String originalReceiptNumber() {
        return null;
    }

    /** The lines printed on the receipt; each kind of transaction gives its own. */
    protected List<Receipt.Line> receiptLines() {
        return List.of();
    }

    private String authorizationCode() {
        if (payment instanceof CreditCardPayment card) {
            return card.getAuthorizationCode();
        }
        if (payment instanceof CheckPayment check) {
            return check.getAuthorizationCode();
        }
        return null;
    }

    /** Cash kept in the drawer for this transaction: the amount paid in cash (the change was given back). */
    public Money cashReceived() {
        if (payment instanceof CashPayment) {
            return payment.getAmount();
        }
        return Money.ZERO;
    }

    /** Cash given back from the drawer: none here; a return or a rental return with a cash refund overrides it. */
    public Money cashRefunded() {
        return Money.ZERO;
    }
}
