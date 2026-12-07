package com.newera.pos.application;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.RentalData;
import com.newera.pos.domain.transactions.RentalReturn;
import java.util.List;

/**
 * RentalReturnHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class RentalReturnHandler {

    private CashierSession session;
    private RentalReturn rentalReturn;

    public String makeNewRentalReturn() {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.makeNewRentalReturn");
    }

    public RentalData findRental(String code) {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.findRental");
    }

    public List<OpenRental> findRentalsOfCustomer(String customerID) {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.findRentalsOfCustomer");
    }

    public RentalData selectRental(String rentalID) {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.selectRental");
    }

    public ConditionResult recordCondition(ItemCondition condition, String damageNote) {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.recordCondition");
    }

    public DamageResult confirmDamage(String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.confirmDamage");
    }

    public PaymentOutcome makePayment(Money amount, TenderType tender) {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.makePayment");
    }

    public ConfirmResult confirmRentalReturn() {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.confirmRentalReturn");
    }

    public RefundOutcome approveCashRefund(String managerID, String pin, String reason) {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.approveCashRefund");
    }

    public RefundOutcome checkRefundStatus() {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.checkRefundStatus");
    }

    public void cancelRentalReturn() {
        throw new UnsupportedOperationException("TODO: RentalReturnHandler.cancelRentalReturn");
    }
}
