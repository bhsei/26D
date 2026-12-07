package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.shared.Money;
import org.junit.jupiter.api.Test;

/** Unit tests of ReturnLineItem (UC2, Contract 7). The SaleLineItem is a fake: 11.00 per unit (price 10.00 + tax 1.00). */
class ReturnLineItemTest {

    private static SaleLineItem saleLine() {
        return new SaleLineItem() {
            @Override
            public Money refundValue(int quantity) {
                return Money.ofCents(1100L * quantity);
            }
        };
    }

    // TC-UC2-01: the refund of a line is the value given by the sale line (price and tax of the sale), FR-23
    @Test
    void refundIsAskedToTheSaleLine() {
        ReturnLineItem line = new ReturnLineItem(saleLine(), 2, ItemCondition.RESELLABLE);
        assertEquals(Money.ofCents(2200), line.refundValue());
        assertEquals(2, line.getQuantity());
    }

    // TC-UC2-02: a damaged item is refunded in the same way, only the stock differs, FR-23
    @Test
    void notResellableItemIsRefundedToo() {
        ReturnLineItem line = new ReturnLineItem(saleLine(), 1, ItemCondition.NOT_RESELLABLE);
        assertEquals(Money.ofCents(1100), line.refundValue());
        assertFalse(line.isResellable());
    }

    // TC-UC2-03: the two names of the conditions (domain model and API) give the same answer
    @Test
    void resellableAndUndamagedGoBackToStock() {
        assertTrue(new ReturnLineItem(saleLine(), 1, ItemCondition.RESELLABLE).isResellable());
        assertTrue(new ReturnLineItem(saleLine(), 1, ItemCondition.UNDAMAGED).isResellable());
        assertFalse(new ReturnLineItem(saleLine(), 1, ItemCondition.DAMAGED).isResellable());
    }

    // TC-UC2-04: the quantity must be a whole number greater than zero, FR-18, FR-22
    @Test
    void quantityMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> new ReturnLineItem(saleLine(), 0, ItemCondition.RESELLABLE));
        assertThrows(IllegalArgumentException.class, () -> new ReturnLineItem(saleLine(), -1, ItemCondition.RESELLABLE));
    }

    @Test
    void saleLineAndConditionAreRequired() {
        assertThrows(NullPointerException.class, () -> new ReturnLineItem(null, 1, ItemCondition.RESELLABLE));
        assertThrows(NullPointerException.class, () -> new ReturnLineItem(saleLine(), 1, null));
    }

    @Test
    void keepsTheSaleLine() {
        SaleLineItem sli = saleLine();
        assertSame(sli, new ReturnLineItem(sli, 1, ItemCondition.RESELLABLE).getSaleLine());
    }
}
