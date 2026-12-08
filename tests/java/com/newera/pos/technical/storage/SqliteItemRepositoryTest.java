package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.FlaggedProduct;
import com.newera.pos.application.interfaces.LocalHold;
import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteItemRepositoryTest {

    private SqliteDatabase db;
    private SqliteItemRepository items;

    @BeforeEach
    void setUp() {
        db = LocalTestDb.withTestData();
        items = new SqliteItemRepository(db);
    }

    @Test
    void findsAProductWithItsPriceAndStock() {
        ProductDescription tent = items.findProduct("P-1001").orElseThrow();
        assertEquals("Tent 2 persons", tent.getName());
        assertEquals(Money.ofCents(8999), tent.getPrice());
        assertEquals(4, tent.getStockLevel());
    }

    @Test
    void anUnknownOrInactiveProductIsNotFound() {
        assertTrue(items.findProduct("P-9999").isEmpty());
        db.inTransaction(c -> SqliteDatabase.update(c, "UPDATE product SET is_active = 0 WHERE item_id = 'P-1002'"));
        assertTrue(items.findProduct("P-1002").isEmpty());
    }

    @Test
    void aRentableProductKeepsItsRentalTerms() {
        ProductDescription kayak = items.findProduct("P-2001").orElseThrow();
        assertEquals(10000, kayak.rentalData().deposit().cents());
        assertEquals(2500, kayak.rentalData().feePerDay().cents());
    }

    @Test
    void findsAnItemWithItsStatusAndProduct() {
        Item rented = items.findItem("KY-0001").orElseThrow();
        assertEquals(ItemStatus.RENTED, rented.status());
        assertEquals("P-2001", rented.description().getItemID());
        assertEquals(ItemStatus.AVAILABLE, items.findItem("KY-0002").orElseThrow().status());
        assertTrue(items.findItem("KY-9999").isEmpty());
    }

    @Test
    void listsOnlyTheProductsBelowTheReorderThreshold() {
        assertTrue(items.listBelowThreshold(20, 0).isEmpty());
        db.inTransaction(c -> SqliteDatabase.update(c, "UPDATE product SET stock_level = 1 WHERE item_id = 'P-1002'"));
        db.inTransaction(c -> SqliteDatabase.update(c, "UPDATE product SET stock_level = 0 WHERE item_id = 'P-1001'"));
        List<FlaggedProduct> flagged = items.listBelowThreshold(20, 0);
        assertEquals(List.of(new FlaggedProduct("P-1001", "Tent 2 persons", 0, 2),
                new FlaggedProduct("P-1002", "Camping stove", 1, 3)), flagged);
    }

    @Test
    void theListOfFlaggedProductsHasPages() {
        db.inTransaction(c -> SqliteDatabase.update(c, "UPDATE product SET stock_level = 0 WHERE item_id IN ('P-1001', 'P-1002')"));
        assertEquals(1, items.listBelowThreshold(1, 0).size());
        assertEquals("P-1002", items.listBelowThreshold(1, 1).get(0).itemID());
        assertTrue(items.listBelowThreshold(1, 2).isEmpty());
    }

    @Test
    void keepsTheLocalHoldsAndRemovesThem() {
        assertEquals(1, items.localHolds().size());
        items.addLocalHold("KY-0002", "R01-000003");
        List<LocalHold> holds = items.localHolds();
        assertEquals(2, holds.size());
        assertTrue(holds.stream().anyMatch(h -> h.serialNumber().equals("KY-0002") && h.transactionID().equals("R01-000003")
                && h.heldSince() != null));
        items.removeLocalHold("KY-0002");
        items.removeLocalHold("KY-0001");
        assertTrue(items.localHolds().isEmpty());
    }

    @Test
    void aSecondHoldOnTheSameItemReplacesTheFirst() {
        items.addLocalHold("KY-0001", "R01-000009");
        assertEquals("R01-000009", items.localHolds().get(0).transactionID());
        assertEquals(1, items.localHolds().size());
    }

    @Test
    void aHoldOnAnUnknownItemIsRefused() {
        assertThrows(StorageException.class, () -> items.addLocalHold("KY-9999", "R01-000009"));
        assertFalse(items.localHolds().isEmpty());
    }
}
