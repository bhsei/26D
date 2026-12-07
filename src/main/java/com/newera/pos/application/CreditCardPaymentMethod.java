package com.newera.pos.application;

import com.newera.pos.application.interfaces.CardReader;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Transaction;

/**
 * CreditCardPaymentMethod: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class CreditCardPaymentMethod implements PaymentMethod {

    private CardReader reader;
    private PaymentService paymentService;
    private TransactionRepository transactions;

    @Override
    public TenderType tenderType() {
        throw new UnsupportedOperationException("TODO: CreditCardPaymentMethod.tenderType");
    }

    @Override
    public PaymentOutcome pay(Transaction t, Money amount) {
        throw new UnsupportedOperationException("TODO: CreditCardPaymentMethod.pay");
    }

    @Override
    public RefundOutcome refund(Payment original, Money amount, String employeeID) {
        throw new UnsupportedOperationException("TODO: CreditCardPaymentMethod.refund");
    }

    @Override
    public void giveUp(Transaction t) {
        throw new UnsupportedOperationException("TODO: CreditCardPaymentMethod.giveUp");
    }
}
