package com.newera.pos.application.interfaces;

import com.newera.pos.domain.transactions.Rental;

/**
 * Answer of StoreDatabaseSync.findOpenRentalOfItem (UC5 step 5): the open rental of the item at another register,
 * NOT_FOUND, or NOT_AVAILABLE when the store database does not answer.
 */
public record RentalResult(Status status, Rental rental) {

    public enum Status { FOUND, NOT_FOUND, NOT_AVAILABLE }

    public static RentalResult found(Rental rental) {
        return new RentalResult(Status.FOUND, rental);
    }

    public static RentalResult notFound() {
        return new RentalResult(Status.NOT_FOUND, null);
    }

    public static RentalResult notAvailable() {
        return new RentalResult(Status.NOT_AVAILABLE, null);
    }
}
