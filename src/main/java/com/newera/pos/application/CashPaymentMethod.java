package com.newera.pos.application;

import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.application.interfaces.DrawerReason;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Transaction;
import java.time.Clock;
import java.util.function.Supplier;

/**
 * CashPaymentMethod: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Cash payment (AD-08, dsd_uc1_makePayment): the payment is recorded with the change due and the cash drawer opens
 * (IR-14). A drawer that does not open does not stop the payment: the cashier opens it with the key (IR-14).
 */
public class CashPaymentMethod implements PaymentMethod {

    private CashDrawer drawer;
    private final Supplier<String> cashierID;
    private final Clock clock;

    /** @param cashierID the employee ID of the cashier of the open session, logged with each drawer opening */
    public CashPaymentMethod(CashDrawer drawer, Supplier<String> cashierID, Clock clock) {
        this.drawer = drawer;
        this.cashierID = cashierID;
        this.clock = clock;
    }

    @Override
    public TenderType tenderType() {
        return TenderType.CASH;
    }

    /** The handler has checked with canBePaid that the amount tendered is at least the total. */
    @Override
    public PaymentOutcome pay(Transaction t, Money amount) {
        CashPayment payment = new CashPayment(t.amountDue(), clock.instant(), amount);
        t.setPayment(payment);
        DrawerStatus drawerStatus = drawer.open(DrawerReason.CASH_PAYMENT, cashierID.get());
        return PaymentOutcome.cashApproved(payment.getChangeDue(), drawerStatus);
    }

    @Override
    public RefundOutcome refund(String transactionID, Payment original, Money amount, String employeeID) {
        DrawerStatus drawerStatus = drawer.open(DrawerReason.CASH_REFUND, employeeID);
        return RefundOutcome.cashPaid(drawerStatus == DrawerStatus.OPENED);
    }

    /** Nothing to undo: a cash payment never waits for an external system. */
    @Override
    public void giveUp(Transaction t) {
    }
}
