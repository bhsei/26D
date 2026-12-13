package com.newera.pos.application;

import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.domain.payments.CheckPayment;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Transaction;
import java.time.Clock;
import java.util.HashSet;
import java.util.Set;

/**
 * CheckPaymentMethod: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Check payment (AD-08): the check is authorized by the Payment Service (IR-16), with the same transaction ID in
 * every retry (IR-02). Like a card, an attempt without answer is voided when the check is given up (AD-07).
 */
public class CheckPaymentMethod implements PaymentMethod {

    private PaymentService paymentService;
    private final String registerID;
    private final Clock clock;
    private final Set<String> unanswered = new HashSet<>();

    public CheckPaymentMethod(PaymentService paymentService, String registerID, Clock clock) {
        this.paymentService = paymentService;
        this.registerID = registerID;
        this.clock = clock;
    }

    @Override
    public TenderType tenderType() {
        return TenderType.CHECK;
    }

    @Override
    public PaymentOutcome pay(Transaction t, Money amount) {
        PaymentResult result = paymentService.authorize(new PaymentRequest(t.transactionID(), registerID, amount,
                TenderType.CHECK, null));
        switch (result.status()) {
            case APPROVED -> {
                unanswered.remove(t.transactionID());
                t.setPayment(new CheckPayment(amount, clock.instant(), result.authorizationCode()));
                return PaymentOutcome.approved(null, result.authorizationCode());
            }
            case DECLINED -> {
                unanswered.remove(t.transactionID());
                return PaymentOutcome.declined(result.reason());
            }
            default -> {
                unanswered.add(t.transactionID());
                return PaymentOutcome.notAvailable();
            }
        }
    }

    @Override
    public RefundOutcome refund(String transactionID, Payment original, Money amount, String employeeID) {
        // 9c: a check cannot be sent back; the refund is paid in cash only when a store manager approves it (FR-25),
        // with approveCashRefund. Nothing is paid and nothing is saved here.
        return RefundOutcome.needsApproval("a check is refunded in cash only with a store manager");
    }

    @Override
    public void giveUp(Transaction t) {
        if (unanswered.remove(t.transactionID())) {
            paymentService.voidAuthorization(t.transactionID());
        }
    }
}
