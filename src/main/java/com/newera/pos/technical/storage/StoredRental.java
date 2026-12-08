package com.newera.pos.technical.storage;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Customer;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalLineItem;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * StoredRental: a completed rental read back from the local database, to find its open lines (UC3 step 4, UC5, start-up).
 * It is built with the public methods of {@link Rental}; the subclass is only needed for the protected setters.
 */
final class StoredRental extends Rental {

    /** One row of {@code rental_line}; the item has the fee per day and the deposit of the rental. */
    record Line(Item item, int days, Money feeTax, boolean closed) {
    }

    StoredRental(String id, Instant dateTime, String customerID, List<Line> lines, boolean taxToBeCorrected, Money total) {
        super(id, dateTime);
        setCustomer(new Customer(customerID));
        List<LineTax> taxes = new ArrayList<>();
        int number = 0;
        for (Line l : lines) {
            RentalLineItem line = addLine(l.item());
            line.setPeriod(l.days());
            if (l.closed()) {
                line.close();
            }
            number++;
            taxes.add(new LineTax(number, l.feeTax()));
        }
        setTax(taxes);
        setTaxToBeCorrected(taxToBeCorrected);
        complete();
        setTotal(total);
    }

    /** The type is the one of the original class, not "STORED_RENTAL" (receipts and Accounting records use it). */
    @Override
    public String transactionType() {
        return "RENTAL";
    }
}
