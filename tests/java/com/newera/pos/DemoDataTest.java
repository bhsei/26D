package com.newera.pos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteItemRepository;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The demo data of PosApplication (-Dpos.demo=true, db/demo_data.sql) can be read by the repositories: products to sell,
 * items to rent, and the rental of the kayak KY-0001 that is 2 days late on the day of the demo (UC5).
 */
class DemoDataTest {

    SqliteDatabase db;

    @BeforeEach
    void setUp() {
        db = SqliteDatabase.inMemory();
        db.createSchema();
        db.ensureRegister("R01");
        db.runScript("/db/demo_data.sql");
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void productsAndItems() {
        SqliteItemRepository items = new SqliteItemRepository(db);
        assertEquals("Headlamp", items.findProduct("P-1004").orElseThrow().getName());
        assertEquals(ItemStatus.AVAILABLE, items.findItem("BK-0001").orElseThrow().status());
        assertEquals(ItemStatus.RENTED, items.findItem("KY-0001").orElseThrow().status());
    }

    @Test
    void lateRentalOfTheKayak() {
        SqliteTransactionRepository transactions = new SqliteTransactionRepository(db, "R01");
        Rental rental = transactions.findOpenRentalOfItem("KY-0001").orElseThrow();
        assertEquals("R01-C000001", rental.customer().getCustomerID());
        assertEquals(LocalDate.now(ZoneOffset.UTC).minusDays(2), rental.lines().get(0).dueDate());
        assertEquals(1, transactions.findOpenRentalsOfCustomer("R01-C000001").size());
        assertTrue(transactions.findCustomer("R01-C000002").isPresent());
        assertEquals("R01-000002", transactions.nextTransactionID());
    }
}
