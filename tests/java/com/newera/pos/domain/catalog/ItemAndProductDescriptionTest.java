package com.newera.pos.domain.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.RentalData;
import org.junit.jupiter.api.Test;

class ItemAndProductDescriptionTest {

    static ProductDescription product(boolean rentable) {
        return new ProductDescription("P-1", "Ladder", Money.ofCents(5000), 2, 1, rentable,
                Money.ofCents(400), Money.ofCents(1500));
    }

    @Test
    void rentalDataHasNameFeePerDayAndDeposit() {
        RentalData data = product(true).rentalData();
        assertEquals("P-1", data.itemID());
        assertEquals("Ladder", data.name());
        assertEquals(Money.ofCents(400), data.feePerDay());
        assertEquals(Money.ofCents(1500), data.deposit());
    }

    @Test
    void productThatIsNotRentableHasNoRentalData() {
        assertThrows(IllegalStateException.class, () -> product(false).rentalData());
    }

    @Test
    void itemKnowsItsStatusAndDescription() {
        ProductDescription p = product(true);
        Item item = new Item("S-9", ItemStatus.AVAILABLE, p);
        assertEquals("S-9", item.getSerialNumber());
        assertEquals(ItemStatus.AVAILABLE, item.status());
        assertEquals(p, item.description());
    }

    @Test
    void markRentedChangesTheStatus() {
        Item item = new Item("S-9", ItemStatus.AVAILABLE, product(true));
        item.markRented();
        assertEquals(ItemStatus.RENTED, item.status());
    }
}
