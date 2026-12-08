package com.newera.pos.domain.payments;

import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * CashPayment: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * The customer gives at least the amount due and gets the change back (FR-10, DR-05).
 */
public class CashPayment extends Payment {

    private Money amountTendered;
    private Money changeDue;

    public CashPayment(Money amount, Instant dateTime, Money amountTendered) {
        super(amount, dateTime);
        this.amountTendered = amountTendered;
        this.changeDue = amountTendered.minus(amount);
    }

    public Money getAmountTendered() {
        return amountTendered;
    }

    public Money getChangeDue() {
        return changeDue;
    }

    @Override
    public TenderType tender() {
        return TenderType.CASH;
    }
}
