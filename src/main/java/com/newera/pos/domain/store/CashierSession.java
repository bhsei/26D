package com.newera.pos.domain.store;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalReturn;
import com.newera.pos.domain.transactions.Return;
import com.newera.pos.domain.transactions.Sale;
import java.time.Instant;

/**
 * CashierSession: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class CashierSession {

    private String sessionID;
    private Instant startTime;
    private Instant endTime;
    private Money openingCash;
    private Money closingCash;
    private Money difference;
    private boolean toReview;
    private boolean isInterrupted;
    private Instant reviewedAt;
    private String reviewReason;

    public Sale createSale(String id) {
        throw new UnsupportedOperationException("TODO: CashierSession.createSale");
    }

    public Return createReturn(String id) {
        throw new UnsupportedOperationException("TODO: CashierSession.createReturn");
    }

    public Rental createRental(String id) {
        throw new UnsupportedOperationException("TODO: CashierSession.createRental");
    }

    public RentalReturn createRentalReturn(String id) {
        throw new UnsupportedOperationException("TODO: CashierSession.createRentalReturn");
    }

    public boolean hasOpenTransaction() {
        throw new UnsupportedOperationException("TODO: CashierSession.hasOpenTransaction");
    }

    public CashCount recordClosingCash(Money amount) {
        throw new UnsupportedOperationException("TODO: CashierSession.recordClosingCash");
    }

    public Money expectedCash() {
        throw new UnsupportedOperationException("TODO: CashierSession.expectedCash");
    }

    public boolean close(Instant now) {
        throw new UnsupportedOperationException("TODO: CashierSession.close");
    }

    public void interrupt(Instant restartTime) {
        throw new UnsupportedOperationException("TODO: CashierSession.interrupt");
    }

    public void markReviewed(Employee manager, String reason, Instant now) {
        throw new UnsupportedOperationException("TODO: CashierSession.markReviewed");
    }
}
