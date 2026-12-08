package com.newera.pos.application.interfaces;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class QuantitiesResultTest {

    // TC-UC2-05: the quantity already returned of a line, 0 for a line that was never returned, FR-21
    @Test
    void returnedQuantityByLine() {
        QuantitiesResult r = QuantitiesResult.found(Map.of(1, 2, 3, 1));
        assertEquals(QuantitiesResult.Status.FOUND, r.status());
        assertEquals(2, r.returnedOf(1));
        assertEquals(0, r.returnedOf(2));
        assertEquals(1, r.returnedOf(3));
    }

    // TC-UC2-06: the store database does not answer: no quantity is known, review #70 E-2
    @Test
    void notAvailableHasNoQuantity() {
        QuantitiesResult r = QuantitiesResult.notAvailable();
        assertEquals(QuantitiesResult.Status.NOT_AVAILABLE, r.status());
        assertEquals(0, r.returnedOf(1));
    }
}
