package com.newera.pos.application.interfaces;

import java.time.Instant;

/**
 * StockDifference: a row of {@code stock_difference}. The store database set the stock level to zero because a
 * transaction would have made it negative, and recorded the quantity that was missing; a store manager checks the
 * stock (FR-19, FR-68).
 *
 * @param differenceID     number made by the store database
 * @param itemID           the product
 * @param productName      name of the product, to show it
 * @param registerID       register of the transaction that found the difference
 * @param transactionID    that transaction
 * @param missingQuantity  how many units the stock level was short
 * @param recordedAt       when it was recorded
 */
public record StockDifference(long differenceID, String itemID, String productName, String registerID, String transactionID,
                              int missingQuantity, Instant recordedAt) {
}
