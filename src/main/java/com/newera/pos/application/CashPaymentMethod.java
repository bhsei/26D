package com.newera.pos.application;

import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Transaction;

/**
 * CashPaymentMethod: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class CashPaymentMethod implements PaymentMethod {

    private CashDrawer drawer;

    @Override
    public TenderType tenderType() {
        throw new UnsupportedOperationException("TODO: CashPaymentMethod.tenderType");
    }

    @Override
    public PaymentOutcome pay(Transaction t, Money amount) {
        throw new UnsupportedOperationException("TODO: CashPaymentMethod.pay");
    }

    @Override
    public RefundOutcome refund(Payment original, Money amount, String employeeID) {
        throw new UnsupportedOperationException("TODO: CashPaymentMethod.refund");
    }

    @Override
    public void giveUp(Transaction t) {
        throw new UnsupportedOperationException("TODO: CashPaymentMethod.giveUp");
    }
}
