package com.newera.pos.application;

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

    private CashierSession session;
    private Return ret;

    public String makeNewReturn() {
        throw new UnsupportedOperationException("TODO: ReturnHandler.makeNewReturn");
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

    public void cancelReturn() {
        throw new UnsupportedOperationException("TODO: ReturnHandler.cancelReturn");
    }
}
