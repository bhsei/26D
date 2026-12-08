package com.newera.pos.application.interfaces;

import java.util.Map;

/**
 * Answer of StoreDatabaseSync.returnedQuantities (UC2, review #67): for a sale, the quantity already returned at
 * the other registers, by line number of the sale, or NOT_AVAILABLE when the store database does not answer.
 * When the store database does not answer, the return is refused (SALE_NOT_AVAILABLE, review #70 E-2).
 */
public record QuantitiesResult(Status status, Map<Integer, Integer> quantities) {

    public enum Status { FOUND, NOT_AVAILABLE }

    public QuantitiesResult {
        quantities = Map.copyOf(quantities);
    }

    public static QuantitiesResult found(Map<Integer, Integer> quantitiesByLine) {
        return new QuantitiesResult(Status.FOUND, quantitiesByLine);
    }

    public static QuantitiesResult notAvailable() {
        return new QuantitiesResult(Status.NOT_AVAILABLE, Map.of());
    }

    /** Quantity already returned for the line; 0 when no return was made for it. */
    public int returnedOf(int lineNumber) {
        return quantities.getOrDefault(lineNumber, 0);
    }
}
