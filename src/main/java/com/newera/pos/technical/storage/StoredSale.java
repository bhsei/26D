package com.newera.pos.technical.storage;

import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.Sale;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * StoredSale: a completed sale read back from the local database, for a return (UC2). It is built with the public
 * methods of {@link Sale}; the subclass is only needed for the protected setters of the tax flag and of the total.
 * The unit price of each line is the price paid, not the price of the catalog today.
 */
final class StoredSale extends Sale {

    /** One row of {@code sale_line}; the product has the price that was paid. */
    record Line(ProductDescription product, int quantity, Money tax, String priceOverriddenBy) {
    }

    StoredSale(String id, Instant dateTime, List<Line> lines, boolean taxToBeCorrected, Money total) {
        super(id, dateTime);
        List<LineTax> taxes = new ArrayList<>();
        int number = 0;
        for (Line l : lines) {
            addLineItem(l.product(), l.quantity());
            number++;
            if (l.priceOverriddenBy() != null) {
                overridePrice(number, l.product().getPrice(),
                        new Employee(l.priceOverriddenBy(), l.priceOverriddenBy(), EmployeeRole.STORE_MANAGER, true));
            }
            taxes.add(new LineTax(number, l.tax()));
        }
        setTax(taxes);
        setTaxToBeCorrected(taxToBeCorrected);
        complete();
        setTotal(total);
    }

    /** The type is the one of the original class, not "STORED_SALE" (receipts and Accounting records use it). */
    @Override
    public String transactionType() {
        return "SALE";
    }
}
