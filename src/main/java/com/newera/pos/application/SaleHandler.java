package com.newera.pos.application;

import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.Sale;
import java.util.List;

/**
 * SaleHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class SaleHandler {

    private CashierSession session;
    private Sale sale;

    public String makeNewSale() {
        throw new UnsupportedOperationException("TODO: SaleHandler.makeNewSale");
    }

    public LineResult enterItem(String itemID, int quantity) {
        throw new UnsupportedOperationException("TODO: SaleHandler.enterItem");
    }

    public Money removeItem(int lineNumber) {
        throw new UnsupportedOperationException("TODO: SaleHandler.removeItem");
    }

    public LineResult overridePrice(int lineNumber, Money newPrice, String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: SaleHandler.overridePrice");
    }

    public TotalResult endSale() {
        throw new UnsupportedOperationException("TODO: SaleHandler.endSale");
    }

    public PaymentOutcome makePayment(Money amount, TenderType tender) {
        throw new UnsupportedOperationException("TODO: SaleHandler.makePayment");
    }

    public void cancelSale() {
        throw new UnsupportedOperationException("TODO: SaleHandler.cancelSale");
    }

    public List<TenderStatus> getAvailableTenders() {
        throw new UnsupportedOperationException("TODO: SaleHandler.getAvailableTenders");
    }
}
