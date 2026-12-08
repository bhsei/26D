package com.newera.pos.application.interfaces;

import java.time.Instant;

/**
 * RentalConflict: a row of {@code sync_conflict} that is not resolved: two rentals of the same item, made when a register
 * was offline, found when it sent its transactions (AD-05, BR-11). The rental that has the item is the one that is
 * kept when the store manager resolves the conflict.
 *
 * @param conflictID           ID of the conflict
 * @param serialNumber         the item that was rented twice
 * @param transactionID        the rental that was found at the synchronisation
 * @param otherTransactionID   the other rental of the same item
 * @param foundAt              when it was found
 */
public record RentalConflict(String conflictID, String serialNumber, String transactionID, String otherTransactionID,
                             Instant foundAt) {
}
