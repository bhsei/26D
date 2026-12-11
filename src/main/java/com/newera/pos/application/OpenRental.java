package com.newera.pos.application;

import java.time.LocalDate;
import java.util.List;

/**
 * OpenRental: value class used in the signatures of the design classes, not drawn in the diagrams.
 * One open rental of a customer in the answer of {@code findRentalsOfCustomer} (Contract 24, UC5 5b): the rental ID,
 * the rental date, the items still out (name and serial number) and the first due date of those items
 * (system_interfaces.md §3.5: "open rentals (ID, item, due date)").
 */
public record OpenRental(String rentalID, LocalDate rentalDate, List<String> items, LocalDate dueDate) {

    public OpenRental {
        items = List.copyOf(items);
    }
}
