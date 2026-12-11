package com.newera.pos.application;

import java.util.List;

/**
 * Answer of {@code findRentalsOfCustomer} (Contract 24, UC5 5b, dsd_uc5_find_rental): FOUND with the open rentals of
 * the customer (the list can be empty); CUSTOMER_NOT_FOUND (404); STORE_NOT_AVAILABLE when the store database does
 * not answer, with only the open rentals of this register (409).
 */
public record OpenRentalsResult(Status status, List<OpenRental> rentals) {

    public enum Status { FOUND, CUSTOMER_NOT_FOUND, STORE_NOT_AVAILABLE }

    public OpenRentalsResult {
        rentals = List.copyOf(rentals);
    }

    public static OpenRentalsResult of(Status status, List<OpenRental> rentals) {
        return new OpenRentalsResult(status, rentals);
    }

    public static OpenRentalsResult customerNotFound() {
        return new OpenRentalsResult(Status.CUSTOMER_NOT_FOUND, List.of());
    }
}
