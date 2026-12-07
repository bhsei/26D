package com.newera.pos.application.interfaces;

import com.newera.pos.domain.transactions.Rental;
import java.util.List;

/** Answer of StoreDatabaseSync.findOpenRentalsOfCustomer: the open rentals at the other registers, or NOT_AVAILABLE. */
public record RentalsResult(Status status, List<Rental> rentals) {

    public enum Status { FOUND, NOT_FOUND, NOT_AVAILABLE }

    public RentalsResult {
        rentals = List.copyOf(rentals);
    }

    public static RentalsResult found(List<Rental> rentals) {
        return new RentalsResult(rentals.isEmpty() ? Status.NOT_FOUND : Status.FOUND, rentals);
    }

    public static RentalsResult notAvailable() {
        return new RentalsResult(Status.NOT_AVAILABLE, List.of());
    }
}
