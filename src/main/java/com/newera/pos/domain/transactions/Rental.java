package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.payments.Payment;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Rental: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class Rental extends Transaction {

    private LocalDate rentalDate;
    private boolean isPaid;

    public RentalLineItem addLine(Item item) {
        throw new UnsupportedOperationException("TODO: Rental.addLine");
    }

    public boolean hasItem(String serialNumber) {
        throw new UnsupportedOperationException("TODO: Rental.hasItem");
    }

    public LineTerms setPeriod(int lineNumber, int days) {
        throw new UnsupportedOperationException("TODO: Rental.setPeriod");
    }

    public void setCustomer(Customer customer) {
        throw new UnsupportedOperationException("TODO: Rental.setCustomer");
    }

    public Customer registerNewCustomer(String customerID) {
        throw new UnsupportedOperationException("TODO: Rental.registerNewCustomer");
    }

    public boolean hasOverdueLine(LocalDate today) {
        throw new UnsupportedOperationException("TODO: Rental.hasOverdueLine");
    }

    public List<TaxLine> taxLines() {
        throw new UnsupportedOperationException("TODO: Rental.taxLines");
    }

    public void setTax(List<LineTax> taxPerLine) {
        throw new UnsupportedOperationException("TODO: Rental.setTax");
    }

    public void applyDefaultTaxRate(BigDecimal rate) {
        throw new UnsupportedOperationException("TODO: Rental.applyDefaultTaxRate");
    }

    public RentalTotals complete() {
        throw new UnsupportedOperationException("TODO: Rental.complete");
    }

    public void setItemsRented() {
        throw new UnsupportedOperationException("TODO: Rental.setItemsRented");
    }

    public OpenLineResult openLine() {
        throw new UnsupportedOperationException("TODO: Rental.openLine");
    }

    public OpenLineResult openLineFor(String code) {
        throw new UnsupportedOperationException("TODO: Rental.openLineFor");
    }

    public boolean hasOpenLine() {
        throw new UnsupportedOperationException("TODO: Rental.hasOpenLine");
    }

    public Payment payment() {
        throw new UnsupportedOperationException("TODO: Rental.payment");
    }

    public void close(boolean refundPending) {
        throw new UnsupportedOperationException("TODO: Rental.close");
    }
}
