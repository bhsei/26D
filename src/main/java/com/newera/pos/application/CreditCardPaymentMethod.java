package com.newera.pos.application;

import com.newera.pos.application.interfaces.CardReadResult;
import com.newera.pos.application.interfaces.CardReader;
import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.RefundRequest;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Transaction;
import java.time.Clock;
import java.util.HashSet;
import java.util.Set;

/**
 * CreditCardPaymentMethod: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Card payment (AD-08, dsd_uc1_makePayment): the card is read by the card reader and its token goes only to the
 * Payment Service (DC-06, AD-09); the token is never stored or logged. Every attempt of a transaction uses its
 * transaction ID, so a retry never charges twice (IR-02). When an attempt got no answer (NOT_AVAILABLE) and the
 * cashier gives up the card, the authorization is voided (AD-07, IR-15).
 */
public class CreditCardPaymentMethod implements PaymentMethod {

    private CardReader reader;
    private PaymentService paymentService;
    private TransactionRepository transactions;
    private final String registerID;
    private final Clock clock;
    private final Set<String> unanswered = new HashSet<>();

    public CreditCardPaymentMethod(CardReader reader, PaymentService paymentService,
                                   TransactionRepository transactions, String registerID, Clock clock) {
        this.reader = reader;
        this.paymentService = paymentService;
        this.transactions = transactions;
        this.registerID = registerID;
        this.clock = clock;
    }

    @Override
    public TenderType tenderType() {
        return TenderType.CREDIT_CARD;
    }

    @Override
    public PaymentOutcome pay(Transaction t, Money amount) {
        CardReadResult read = reader.read();
        if (!read.isOk()) {
            // 9b1a: the Payment Service is not called, so there is nothing to void
            return PaymentOutcome.cardNotRead();
        }
        PaymentResult result = paymentService.authorize(new PaymentRequest(t.transactionID(), registerID, amount,
                TenderType.CREDIT_CARD, read.card().token()));
        switch (result.status()) {
            case APPROVED -> {
                unanswered.remove(t.transactionID());
                // IR-15: voided at the next start-up if the register stops before the sale is saved
                transactions.saveOpenAuthorization(t.transactionID(), result.paymentReference());
                t.setPayment(new CreditCardPayment(amount, clock.instant(), result.last4(),
                        result.authorizationCode(), result.paymentReference()));
                return PaymentOutcome.approved(result.last4(), result.authorizationCode());
            }
            case DECLINED -> {
                unanswered.remove(t.transactionID());
                return PaymentOutcome.declined(result.reason());
            }
            default -> {
                // NOT_AVAILABLE (timeout or error): no payment; a late approval is voided if the card is given up
                unanswered.add(t.transactionID());
                return PaymentOutcome.notAvailable();
            }
        }
    }

    @Override
    public RefundOutcome refund(String transactionID, Payment original, Money amount, String employeeID) {
        if (!(original instanceof CreditCardPayment cardPayment)) {
            throw new IllegalArgumentException("the original payment is not a card payment");
        }
        // the Payment Service gets the transaction ID and the payment reference of the sale, never the card number
        PaymentResult result = paymentService.refund(new RefundRequest(transactionID, cardPayment.getPaymentReference(),
                amount));
        return switch (result.status()) {
            case APPROVED -> RefundOutcome.cardRefunded(result.paymentReference());
            case DECLINED -> RefundOutcome.needsApproval(result.reason());
            // 9b2b: no answer or not finished: ask once with the same transaction ID; only a confirmed result counts
            default -> outcomeOfStatus(paymentService.refundStatus(transactionID));
        };
    }

    private static RefundOutcome outcomeOfStatus(PaymentResult status) {
        return switch (status.status()) {
            case APPROVED -> RefundOutcome.cardRefunded(status.paymentReference());
            case DECLINED -> RefundOutcome.needsApproval(status.reason());
            default -> RefundOutcome.pending();
        };
    }

    /** AD-07, IR-15: after NOT_AVAILABLE the cashier uses another tender or cancels; the authorization is voided. */
    @Override
    public void giveUp(Transaction t) {
        if (unanswered.remove(t.transactionID())) {
            paymentService.voidAuthorization(t.transactionID());
        }
    }
}
