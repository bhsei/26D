package com.newera.pos.application;

import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.shared.Money;
import java.time.LocalDate;

/**
 * Answer of enterRentalItem and selectRentalPeriod (contracts 13 and 14).
 * ADDED: description, item status, fee per day and deposit (line number to choose the period).
 * PERIOD_SET: rental fee, due date and deposit of the line.
 * Other statuses: the item was not added or the period was not set (409, 404 or 400 of the API).
 */
public record RentalLineResult(Status status, int lineNumber, String description, ItemStatus itemStatus,
                               Money feePerDay, Money deposit, Money rentalFee, LocalDate dueDate) {

    public enum Status { ADDED, PERIOD_SET, ALREADY_IN_RENTAL, UNKNOWN_ITEM, ITEM_NOT_AVAILABLE, INVALID_PERIOD }

    public static RentalLineResult added(int lineNumber, String description, ItemStatus itemStatus,
                                         Money feePerDay, Money deposit) {
        return new RentalLineResult(Status.ADDED, lineNumber, description, itemStatus, feePerDay, deposit, null, null);
    }

    public static RentalLineResult periodSet(int lineNumber, Money rentalFee, LocalDate dueDate, Money deposit) {
        return new RentalLineResult(Status.PERIOD_SET, lineNumber, null, null, null, deposit, rentalFee, dueDate);
    }

    public static RentalLineResult rejected(Status status, ItemStatus itemStatus) {
        return new RentalLineResult(status, 0, null, itemStatus, null, null, null, null);
    }

    public boolean isOk() {
        return status == Status.ADDED || status == Status.PERIOD_SET;
    }
}
