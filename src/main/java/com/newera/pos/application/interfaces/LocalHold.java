package com.newera.pos.application.interfaces;

import java.time.Instant;

/**
 * LocalHold: a hold that this register made on an item for a rental (table {@code local_hold} of the data model:
 * serial_number, transaction_id, held_since). At start-up the register releases the holds of rentals that
 * are not open any more (Contract 16, review #71 F-8).
 */
public record LocalHold(String serialNumber, String transactionID, Instant heldSince) {
}
