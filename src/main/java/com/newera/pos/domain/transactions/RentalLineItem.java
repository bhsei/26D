package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.shared.Money;
import java.time.LocalDate;

/**
 * RentalLineItem: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class RentalLineItem {

    private int rentalPeriodDays;
    private Money rentalFee;
    private LocalDate dueDate;
    private Money deposit;

    public LineTerms setPeriod(int days) {
        throw new UnsupportedOperationException("TODO: RentalLineItem.setPeriod");
    }

    public boolean isOverdue(LocalDate today) {
        throw new UnsupportedOperationException("TODO: RentalLineItem.isOverdue");
    }

    public LocalDate dueDate() {
        throw new UnsupportedOperationException("TODO: RentalLineItem.dueDate");
    }

    public Money feePerDay() {
        throw new UnsupportedOperationException("TODO: RentalLineItem.feePerDay");
    }

    public Money deposit() {
        throw new UnsupportedOperationException("TODO: RentalLineItem.deposit");
    }

    public Item item() {
        throw new UnsupportedOperationException("TODO: RentalLineItem.item");
    }

    public void close() {
        throw new UnsupportedOperationException("TODO: RentalLineItem.close");
    }
}
