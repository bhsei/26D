package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;

/** The rental data of a rentable product: name, fee per day and deposit (read by UC3 when an item is entered). */
public record RentalData(String itemID, String name, Money feePerDay, Money deposit) {
}
