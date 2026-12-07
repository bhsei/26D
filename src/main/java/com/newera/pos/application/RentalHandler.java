package com.newera.pos.application;

import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalTotals;

/**
 * RentalHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class RentalHandler {

    private CashierSession session;
    private Rental rental;

    public String makeNewRental() {
        throw new UnsupportedOperationException("TODO: RentalHandler.makeNewRental");
    }

    public CustomerResult enterCustomerID(String customerID) {
        throw new UnsupportedOperationException("TODO: RentalHandler.enterCustomerID");
    }

    public String registerCustomer() {
        throw new UnsupportedOperationException("TODO: RentalHandler.registerCustomer");
    }

    public RentalLineResult enterRentalItem(String serialNumber) {
        throw new UnsupportedOperationException("TODO: RentalHandler.enterRentalItem");
    }

    public RentalLineResult selectRentalPeriod(int lineNumber, int days) {
        throw new UnsupportedOperationException("TODO: RentalHandler.selectRentalPeriod");
    }

    public RentalTotals endRental() {
        throw new UnsupportedOperationException("TODO: RentalHandler.endRental");
    }

    public PaymentOutcome makePayment(Money amount, TenderType tender) {
        throw new UnsupportedOperationException("TODO: RentalHandler.makePayment");
    }

    public void cancelRental() {
        throw new UnsupportedOperationException("TODO: RentalHandler.cancelRental");
    }
}
