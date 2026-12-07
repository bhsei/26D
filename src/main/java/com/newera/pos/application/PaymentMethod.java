package com.newera.pos.application;

import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Transaction;

/**
 * PaymentMethod: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface PaymentMethod {

    TenderType tenderType();

    PaymentOutcome pay(Transaction t, Money amount);

    RefundOutcome refund(Payment original, Money amount, String employeeID);

    void giveUp(Transaction t);
}
