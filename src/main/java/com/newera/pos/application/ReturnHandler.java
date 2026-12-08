package com.newera.pos.application;

import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.Return;

/**
 * ReturnHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class ReturnHandler {

    private final CashierSession session;
    private final TransactionRepository transactions;
    private Return ret;

    public ReturnHandler(CashierSession session, TransactionRepository transactions) {
        this.session = session;
        this.transactions = transactions;
    }

    /** Contract 5: a new return of this session; nothing is saved before it is confirmed. */
    public String makeNewReturn() {
        if (!session.isOpen()) {
            throw new IllegalStateException("A return can only be made inside an open cashier session (FR-20)");
        }
        String id = transactions.nextTransactionID();
        ret = session.createReturn(id);
        return id;
    }

    public SaleView findSale(String receiptNumber) {
        throw new UnsupportedOperationException("TODO: ReturnHandler.findSale");
    }

    public ReturnLineResult enterReturnItem(String itemID, int quantity, ItemCondition condition) {
        throw new UnsupportedOperationException("TODO: ReturnHandler.enterReturnItem");
    }

    public Money removeReturnItem(int lineNumber) {
        throw new UnsupportedOperationException("TODO: ReturnHandler.removeReturnItem");
    }

    public ConfirmResult confirmReturn() {
        throw new UnsupportedOperationException("TODO: ReturnHandler.confirmReturn");
    }

    public RefundOutcome approveCashRefund(String managerID, String pin, String reason) {
        throw new UnsupportedOperationException("TODO: ReturnHandler.approveCashRefund");
    }

    public RefundOutcome checkRefundStatus() {
        throw new UnsupportedOperationException("TODO: ReturnHandler.checkRefundStatus");
    }

    /** Contract 36: the return and its lines are discarded; stock, sale and refund are not changed (FR-24). */
    public void cancelReturn() {
        if (ret == null) {
            throw new IllegalStateException("No return is active");
        }
        if (ret.isComplete()) {
            throw new IllegalStateException("A confirmed return cannot be cancelled");
        }
        session.removeTransaction(ret);
        ret = null;
    }
}
