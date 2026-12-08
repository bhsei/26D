package com.newera.pos.domain.payments;

import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * Payment: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * The one payment of a sale, rental or rental return (BR-18), created by the payment method of its tender (AD-08).
 */
public abstract class Payment {

    private Money amount;
    private Instant dateTime;

    protected Payment(Money amount, Instant dateTime) {
        this.amount = amount;
        this.dateTime = dateTime;
    }

    /** The amount paid (for cash: the amount due, the change is not part of it). */
    public Money getAmount() {
        return amount;
    }

    public Instant getDateTime() {
        return dateTime;
    }

    public abstract TenderType tender();
}
