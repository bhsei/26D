package com.newera.pos.application;

import com.newera.pos.domain.transactions.RentalLineData;

/**
 * Answer of {@code findRental} and {@code selectRental} (contracts 23 and 25, dsd_uc5_find_rental): FOUND with the
 * data of the rented item; NO_OPEN_RENTAL (5a, 404); SERIAL_NUMBER_NEEDED when more than one item of the rental is
 * still out (409, scan the item); RENTAL_NOT_AVAILABLE when the rental is not on this register and the store
 * database does not answer (409); RENTAL_NOT_OPEN when selectRental gets a rental that is not one of the open rentals
 * of the customer (409, 5b).
 */
public record FindRentalResult(Status status, RentalLineData rental) {

    public enum Status { FOUND, NO_OPEN_RENTAL, SERIAL_NUMBER_NEEDED, RENTAL_NOT_AVAILABLE, RENTAL_NOT_OPEN }

    public static FindRentalResult found(RentalLineData rental) {
        return new FindRentalResult(Status.FOUND, rental);
    }

    public static FindRentalResult of(Status status) {
        return new FindRentalResult(status, null);
    }
}
