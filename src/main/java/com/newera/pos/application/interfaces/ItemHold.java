package com.newera.pos.application.interfaces;

import java.time.Instant;

/**
 * ItemHold: the hold of a register on a rentable item for its open rental (table {@code item_hold}, BR-11).
 * Listed for the store manager, who can remove an old hold (M-01).
 */
public record ItemHold(String serialNumber, String registerID, String transactionID, Instant heldSince) {
}
