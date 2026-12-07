package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;

import java.time.LocalDate;
import java.util.List;

/**
 * TaxRequest: what the POS sends to the Tax Calculator (system_interfaces.md §4.1, IR-04).
 * Built by {@code Sale.toTaxRequest()}, {@code Rental.toTaxRequest()} and {@code RentalReturn.toTaxRequest()}.
 * The tax comes back per line, in the same order as {@link #lines()} (data model §6).
 */
public record TaxRequest(String transactionID, Type type, LocalDate date, List<Line> lines) {

    /** Kind of transaction the tax is calculated for. */
    public enum Type { SALE, RETURN, RENTAL, RENTAL_RETURN }

    /** One taxable line: item ID, quantity and line subtotal (before tax). */
    public record Line(String itemID, int quantity, Money subtotal) { }

    public TaxRequest {
        lines = List.copyOf(lines);
    }
}
