package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.Catalog;
import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.QuantitiesResult;
import com.newera.pos.application.interfaces.RentalConflict;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.SessionLookup;
import com.newera.pos.application.interfaces.SessionToReview;
import com.newera.pos.application.interfaces.StockDifference;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.application.interfaces.SyncResult;
import com.newera.pos.application.interfaces.TransactionResult;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.Return;
import com.newera.pos.domain.transactions.Sale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of the class that talks to the store database, against a real PostgreSQL (skipped when there is none, see
 * {@link StoreTestDb}). Register R01 has the test data ({@code test_data_local.sql}, the same transactions are in the store
 * database already); register R02 starts empty, copies the master data, and sends its own records.
 */
class JdbcStoreDatabaseSyncTest {

    private static final Instant NOW = Instant.parse("2026-12-04T10:00:00Z");
    private static final Employee CASHIER = new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true);
    private static final Employee MANAGER = new Employee("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true);

    private final AtomicBoolean down = new AtomicBoolean(false);
    private JdbcStoreDatabaseSync.ConnectionSource source;
    private SqliteDatabase localA;
    private JdbcStoreDatabaseSync syncA;          // register R01, with the test data
    private SqliteDatabase localB;
    private JdbcStoreDatabaseSync syncB;          // register R02, empty
    private SqliteTransactionRepository repoB;
    private SqliteItemRepository itemsB;

    @BeforeEach
    void setUp() {
        StoreTestDb.reset();
        JdbcStoreDatabaseSync.ConnectionSource real = StoreTestDb.registerConnections();
        source = () -> {
            if (down.get()) {
                throw new SQLException("The store database is down", "08001");
            }
            return real.open();
        };
        localA = LocalTestDb.withTestData();
        syncA = new JdbcStoreDatabaseSync(source, localA, "R01");
        localB = SqliteDatabase.inMemory();
        localB.createSchema();
        localB.ensureRegister("R02");
        syncB = new JdbcStoreDatabaseSync(source, localB, "R02");
        repoB = new SqliteTransactionRepository(localB, "R02");
        itemsB = new SqliteItemRepository(localB);
    }

    @AfterEach
    void tearDown() {
        if (localA != null) {
            localA.close();
            localB.close();
        }
    }

    /** R02 copies the master data and opens its session. */
    private void startRegisterB() {
        assertTrue(syncB.copyMasterDataDown().isOk());
        new SqliteSessionRepository(localB, "R02").open(new CashierSession("R02-S0001", CASHIER, NOW, Money.ofCents(20000)));
    }

    private Sale saleB(String id, String itemID, int quantity) {
        return saleB(id, itemID, quantity, false);
    }

    private Sale saleB(String id, String itemID, int quantity, boolean byCard) {
        Sale sale = new Sale(id, NOW);
        sale.addLineItem(itemsB.findProduct(itemID).orElseThrow(), quantity);
        sale.setTax(List.of(new LineTax(1, Money.ofCents(100))));
        sale.complete();
        sale.reduceStock();
        sale.setPayment(byCard ? new CreditCardPayment(sale.getTotal(), NOW, "4242", "AUTH-7", "PAY-REF-1")
                : new CashPayment(sale.getTotal(), NOW, sale.getTotal()));
        return sale;
    }

    private void saveB(Sale sale) {
        repoB.saveCompleted(sale, sale.createAccountingRecord());
    }

    private Rental rentalB(String id, String serial) {
        Rental rental = new Rental(id, NOW);
        rental.registerNewCustomer(repoB.nextCustomerID());
        rental.addLine(itemsB.findItem(serial).orElseThrow());
        rental.setPeriod(1, 3);
        rental.setTax(List.of(new LineTax(1, Money.ofCents(619))));
        rental.complete();
        rental.setPayment(new CashPayment(rental.getTotal(), NOW, Money.ofCents(30000)));
        return rental;
    }

    // ---- holds ----

    @Test
    void anAvailableItemIsHeldAndTheSameRentalMayAskAgain() {
        assertEquals(HoldResult.HELD, syncB.putHold("KY-0002", "R02-000001"));
        assertEquals(HoldResult.HELD, syncB.putHold("KY-0002", "R02-000001"));
        assertEquals("R02", StoreTestDb.text("SELECT register_id FROM item_hold WHERE serial_number = 'KY-0002'"));
    }

    @Test
    void anItemHeldByAnotherRegisterOrRentedCannotBeHeld() {
        assertEquals(HoldResult.HELD, syncA.putHold("KY-0002", "R01-000009"));
        assertEquals(HoldResult.HELD_BY_OTHER, syncB.putHold("KY-0002", "R02-000001"));
        assertEquals(HoldResult.HELD_BY_OTHER, syncB.putHold("KY-0001", "R02-000001"));      // rented, with a hold of R01
        assertEquals(HoldResult.HELD_BY_OTHER, syncB.putHold("KY-9999", "R02-000001"));      // not in the store database
    }

    @Test
    void aHoldIsRemovedByTheRentalThatMadeIt() {
        syncB.putHold("KY-0002", "R02-000001");
        syncB.removeHold("KY-0002", "R02-000001");
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM item_hold WHERE serial_number = 'KY-0002'"));
        assertEquals(0, LocalTestDb.count(localB, "SELECT count(*) FROM store_sync_list"));
    }

    @Test
    void whenTheStoreDatabaseIsDownTheRemovalOfAHoldWaitsInTheListAndIsSentLater() {
        syncB.putHold("KY-0002", "R02-000001");
        down.set(true);
        assertEquals(HoldResult.NOT_AVAILABLE, syncB.putHold("KY-0002", "R02-000002"));
        syncB.removeHold("KY-0002", "R02-000001");
        assertEquals(1, LocalTestDb.count(localB, "SELECT count(*) FROM store_sync_list WHERE kind = 'HOLD_RELEASE' AND sent_at IS NULL"));
        assertEquals(SyncResult.Status.NOT_AVAILABLE, syncB.sendWaitingRecordsUp().status());
        down.set(false);
        SyncResult sent = syncB.sendWaitingRecordsUp();
        assertEquals(SyncResult.Status.OK, sent.status());
        assertEquals(1, sent.count());
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM item_hold WHERE serial_number = 'KY-0002'"));
    }

    @Test
    void theHoldsArePagedAndOldestFirst() {
        syncB.putHold("KY-0002", "R02-000001");
        Page<ItemHold> first = syncA.listHolds(1, 0);
        assertEquals(Page.Status.OK, first.status());
        assertEquals("KY-0001", first.items().get(0).serialNumber());
        assertEquals("R01", first.items().get(0).registerID());
        assertEquals("R01-000002", first.items().get(0).transactionID());
        assertTrue(first.hasMore());
        Page<ItemHold> second = syncA.listHolds(1, 1);
        assertEquals("KY-0002", second.items().get(0).serialNumber());
        assertFalse(second.hasMore());
    }

    @Test
    void aListAnswersNotAvailableWhenTheStoreDatabaseIsDown() {
        down.set(true);
        assertEquals(Page.Status.NOT_AVAILABLE, syncA.listHolds(10, 0).status());
        assertTrue(syncA.listHolds(10, 0).items().isEmpty());
        assertEquals(Page.Status.NOT_AVAILABLE, syncA.listStockDifferences(10, 0).status());
        assertEquals(Page.Status.NOT_AVAILABLE, syncA.listSessionsToReview(10, 0).status());
        assertEquals(Page.Status.NOT_AVAILABLE, syncA.listRentalConflicts(10, 0).status());
    }

    @Test
    void aPageNeedsALimitOfAtLeastOne() {
        assertThrows(IllegalArgumentException.class, () -> syncA.listHolds(0, 0));
        assertThrows(IllegalArgumentException.class, () -> syncA.listHolds(5, -1));
    }

    // ---- what other registers did ----

    @Test
    void findsATransactionOfAnotherRegisterWithItsLines() {
        TransactionResult found = syncB.findTransaction("R01-000001");
        assertEquals(TransactionResult.Status.FOUND, found.status());
        Sale sale = assertInstanceOf(Sale.class, found.transaction());
        assertEquals(2, sale.lines().size());
        assertEquals(13476, sale.getTotal().cents());
        assertEquals(TransactionResult.Status.NOT_FOUND, syncB.findTransaction("R01-009999").status());
        down.set(true);
        assertEquals(TransactionResult.Status.NOT_AVAILABLE, syncB.findTransaction("R01-000001").status());
    }

    @Test
    void findsACustomerOfAnotherRegister() {
        CustomerResult found = syncB.findCustomer("R01-C000001");
        assertEquals(CustomerResult.Status.FOUND, found.status());
        assertEquals("R01-C000001", found.customer().getCustomerID());
        assertEquals(CustomerResult.Status.NOT_FOUND, syncB.findCustomer("R09-C000001").status());
        down.set(true);
        assertEquals(CustomerResult.Status.NOT_AVAILABLE, syncB.findCustomer("R01-C000001").status());
    }

    @Test
    void theOpenRentalsAreThoseOfTheOtherRegisters() {
        RentalsResult atB = syncB.findOpenRentalsOfCustomer("R01-C000001");
        assertEquals(RentalsResult.Status.FOUND, atB.status());
        assertEquals("R01-000002", atB.rentals().get(0).transactionID());
        assertTrue(atB.rentals().get(0).hasItem("KY-0001"));
        assertEquals(RentalsResult.Status.NOT_FOUND, syncA.findOpenRentalsOfCustomer("R01-C000001").status());   // its own rental
        assertEquals("R01-000002", syncB.findOpenRentalOfItem("KY-0001").rental().transactionID());
        assertEquals(RentalResult.Status.NOT_FOUND, syncA.findOpenRentalOfItem("KY-0001").status());
        assertEquals(RentalResult.Status.NOT_FOUND, syncB.findOpenRentalOfItem("KY-0002").status());
        down.set(true);
        assertEquals(RentalsResult.Status.NOT_AVAILABLE, syncB.findOpenRentalsOfCustomer("R01-C000001").status());
        assertEquals(RentalResult.Status.NOT_AVAILABLE, syncB.findOpenRentalOfItem("KY-0001").status());
    }

    @Test
    void aRentalThatWasReturnedIsNotOpenAnyMore() {
        StoreTestDb.exec("INSERT INTO pos_transaction (transaction_id, type, session_id, customer_id, created_at, subtotal_cents, tax_cents,"
                + " total_cents, is_complete, tax_to_correct) VALUES ('R01-000003', 'RENTAL_RETURN', 'R01-S0001', 'R01-C000001', now(),"
                + " 0, 0, 0, TRUE, FALSE)");
        StoreTestDb.exec("INSERT INTO rental_return_line (transaction_id, line_no, rental_transaction_id, rental_line_no, returned_at,"
                + " condition, days_late, late_fee_cents, late_fee_tax_cents, amount_kept_cents, amount_due_cents, refund_total_cents)"
                + " VALUES ('R01-000003', 1, 'R01-000002', 1, now(), 'UNDAMAGED', 0, 0, 0, 0, 0, 10000)");
        assertEquals(RentalsResult.Status.NOT_FOUND, syncB.findOpenRentalsOfCustomer("R01-C000001").status());
    }

    @Test
    void theReturnedQuantitiesDoNotCountTheReturnsOfTheOwnRegister() {
        StoreTestDb.exec("INSERT INTO cashier_session (session_id, register_id, employee_id, start_time, opening_cash_cents, to_review,"
                + " is_interrupted) VALUES ('R02-S0001', 'R02', 'E-100', now(), 0, FALSE, FALSE)");
        for (String[] r : new String[][] {{"R01-000005", "R01-S0001"}, {"R02-000005", "R02-S0001"}}) {
            StoreTestDb.exec("INSERT INTO pos_transaction (transaction_id, type, session_id, created_at, subtotal_cents, tax_cents,"
                    + " total_cents, is_complete, tax_to_correct, original_transaction_id) VALUES ('" + r[0] + "', 'RETURN', '" + r[1]
                    + "', now(), 0, 0, 0, TRUE, FALSE, 'R01-000001')");
            StoreTestDb.exec("INSERT INTO return_line (transaction_id, line_no, original_transaction_id, original_line_no, quantity,"
                    + " condition, price_paid_cents, refund_cents, refund_tax_cents) VALUES ('" + r[0] + "', 1, 'R01-000001', 1, 1,"
                    + " 'RESELLABLE', 8999, 8999, 742)");
        }
        QuantitiesResult atR01 = syncA.returnedQuantities("R01-000001");
        assertEquals(QuantitiesResult.Status.FOUND, atR01.status());
        assertEquals(Map.of(1, 1), atR01.quantities());                    // only the return of R02
        assertEquals(1, atR01.returnedOf(1));
        assertEquals(0, atR01.returnedOf(2));
        assertEquals(Map.of(1, 1), syncB.returnedQuantities("R01-000001").quantities());   // only the return of R01
        assertTrue(syncA.returnedQuantities("R01-000002").quantities().isEmpty());
        down.set(true);
        assertEquals(QuantitiesResult.Status.NOT_AVAILABLE, syncA.returnedQuantities("R01-000001").status());
    }

    // ---- sessions to review ----

    @Test
    void findsASessionToReviewOrSaysWhyNot() {
        assertEquals(SessionLookup.NOT_FOUND, syncA.findSessionToReview("R01-S9999"));
        assertEquals(SessionLookup.NOT_TO_REVIEW, syncA.findSessionToReview("R01-S0001"));
        StoreTestDb.exec("UPDATE cashier_session SET to_review = TRUE WHERE session_id = 'R01-S0001'");
        assertEquals(SessionLookup.TO_REVIEW, syncA.findSessionToReview("R01-S0001"));
        down.set(true);
        assertEquals(SessionLookup.NOT_AVAILABLE, syncA.findSessionToReview("R01-S0001"));
    }

    @Test
    void listsTheSessionsToReviewOfAllRegisters() {
        StoreTestDb.exec("UPDATE cashier_session SET to_review = TRUE, end_time = now(), difference_cents = -1200 WHERE session_id = 'R01-S0001'");
        Page<SessionToReview> page = syncB.listSessionsToReview(10, 0);
        assertEquals(1, page.items().size());
        SessionToReview s = page.items().get(0);
        assertEquals("R01-S0001", s.sessionID());
        assertEquals("R01", s.registerID());
        assertEquals("E-100", s.employeeID());
        assertEquals(Money.ofCents(-1200), s.difference());
        assertNotNull(s.endTime());
        assertFalse(s.interrupted());
    }

    @Test
    void aReviewIsRecordedOnceAndThenTheSessionIsNotToReview() {
        StoreTestDb.exec("UPDATE cashier_session SET to_review = TRUE WHERE session_id = 'R01-S0001'");
        assertEquals(StoreResult.OK, syncB.recordSessionReview("R01-S0001", "E-200", "Counted again"));
        assertEquals("E-200", StoreTestDb.text("SELECT reviewed_by FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals("Counted again", StoreTestDb.text("SELECT review_reason FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertNotNull(StoreTestDb.text("SELECT reviewed_at::text FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals(SessionLookup.NOT_TO_REVIEW, syncA.findSessionToReview("R01-S0001"));
        assertEquals(StoreResult.NOT_TO_REVIEW, syncA.recordSessionReview("R01-S0001", "E-201", "Too late"));
        assertEquals("E-200", StoreTestDb.text("SELECT reviewed_by FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertTrue(syncA.listSessionsToReview(10, 0).items().isEmpty());
        down.set(true);
        assertEquals(StoreResult.NOT_AVAILABLE, syncA.recordSessionReview("R01-S0001", "E-200", "x"));
    }

    @Test
    void theReviewComesBackToTheRegisterWithTheNextCopyOfTheMasterData() {
        StoreTestDb.exec("UPDATE cashier_session SET to_review = TRUE WHERE session_id = 'R01-S0001'");
        localA.inTransaction(c -> SqliteDatabase.update(c, "UPDATE cashier_session SET to_review = 1 WHERE session_id = 'R01-S0001'"));
        syncB.recordSessionReview("R01-S0001", "E-200", "Counted again");
        assertTrue(syncA.copyMasterDataDown().isOk());
        assertEquals(0, LocalTestDb.count(localA, "SELECT to_review FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals("E-200", LocalTestDb.text(localA, "SELECT reviewed_by FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals("Counted again", LocalTestDb.text(localA, "SELECT review_reason FROM cashier_session WHERE session_id = 'R01-S0001'"));
    }

    // ---- settings and catalog ----

    @Test
    void changesAndAddsASetting() {
        assertEquals(StoreResult.OK, syncA.changeSetting("employee_list_max_age_hours", "12", "E-200"));
        assertEquals(StoreResult.OK, syncA.changeSetting("default_tax_rate", "0.0825", "E-200"));
        assertEquals("12", StoreTestDb.text("SELECT setting_value FROM settings WHERE setting_key = 'employee_list_max_age_hours'"));
        assertEquals("0.0825", StoreTestDb.text("SELECT setting_value FROM settings WHERE setting_key = 'default_tax_rate'"));
        down.set(true);
        assertEquals(StoreResult.NOT_AVAILABLE, syncA.changeSetting("default_tax_rate", "0.09", "E-200"));
    }

    private static ProductDescription product(String id, String name, long price, int stock, boolean rentable) {
        return new ProductDescription(id, name, Money.ofCents(price), stock, 2, rentable, rentable ? Money.ofCents(2500) : null,
                rentable ? Money.ofCents(10000) : null);
    }

    @Test
    void writesTheCatalogInOneTransactionWithTheNameAndDateOfTheFile() {
        ProductDescription tent = product("P-1001", "Tent 2 persons XL", 9999, 100, false);
        ProductDescription lamp = product("P-1003", "Lamp", 1500, 7, false);
        ProductDescription kayak = product("P-2001", "Kayak (rental)", 45000, 100, true);
        Catalog catalog = new Catalog(List.of(tent, lamp, kayak), List.of(
                new Item("KY-0001", ItemStatus.AVAILABLE, kayak),             // it is rented in the store database: keeps RENTED
                new Item("KY-0002", ItemStatus.UNDER_MAINTENANCE, kayak),
                new Item("KY-0003", ItemStatus.AVAILABLE, kayak)));
        CatalogFileInfo file = new CatalogFileInfo("catalog-1204.csv", Instant.parse("2026-12-04T06:00:00Z"));
        assertEquals(StoreResult.OK, syncA.writeCatalog(catalog, file, null));
        assertEquals("Tent 2 persons XL", StoreTestDb.text("SELECT name FROM product WHERE item_id = 'P-1001'"));
        assertEquals(9999, StoreTestDb.count("SELECT price_cents FROM product WHERE item_id = 'P-1001'"));
        assertEquals(4, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));        // not changed
        assertEquals(0, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1003'"));        // new: the file has no stock
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM product WHERE item_id = 'P-1002' AND is_active"));   // not in the file
        assertEquals("RENTED", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        assertEquals("UNDER_MAINTENANCE", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertEquals("AVAILABLE", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0003'"));
        assertEquals(2500, StoreTestDb.count("SELECT rental_fee_per_day_cents FROM product WHERE item_id = 'P-2001'"));
        assertEquals("catalog-1204.csv", StoreTestDb.text("SELECT setting_value FROM settings WHERE setting_key = 'catalog_file_name'"));
        assertEquals("2026-12-04T06:00:00Z", StoreTestDb.text("SELECT setting_value FROM settings WHERE setting_key = 'catalog_file_date'"));
    }

    @Test
    void aCatalogThatFailsLeavesTheOldCatalog() {
        ProductDescription other = product("P-7777", "Other", 100, 1, false);
        ProductDescription unknown = product("P-8888", "Not in the catalog", 100, 1, false);
        Catalog catalog = new Catalog(List.of(other), List.of(new Item("X-1", ItemStatus.AVAILABLE, unknown)));   // the item has no product
        assertEquals(StoreResult.NOT_AVAILABLE, syncA.writeCatalog(catalog, new CatalogFileInfo("bad.csv", NOW), null));
        assertEquals(3, StoreTestDb.count("SELECT count(*) FROM product WHERE is_active"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM product WHERE item_id = 'P-7777'"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM settings WHERE setting_key = 'catalog_file_name'"));
    }

    @Test
    void aCatalogWithoutProductsDoesNotSwitchOffTheOldOne() {
        assertEquals(StoreResult.OK, syncA.writeCatalog(new Catalog(), new CatalogFileInfo("empty.csv", NOW), null));
        assertEquals(3, StoreTestDb.count("SELECT count(*) FROM product WHERE is_active"));
    }

    // ---- master data down ----

    @Test
    void copiesTheMasterDataToAnEmptyRegister() {
        SyncResult result = syncB.copyMasterDataDown();
        assertEquals(SyncResult.Status.OK, result.status());
        assertTrue(result.count() >= 3 + 2 + 1 + 1);
        assertEquals(3, LocalTestDb.count(localB, "SELECT count(*) FROM product"));
        assertEquals(4, LocalTestDb.count(localB, "SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals(2, LocalTestDb.count(localB, "SELECT count(*) FROM item"));
        assertEquals("RENTED", LocalTestDb.text(localB, "SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        assertEquals("24", LocalTestDb.text(localB, "SELECT setting_value FROM settings WHERE setting_key = 'employee_list_max_age_hours'"));
        assertEquals(1, LocalTestDb.count(localB, "SELECT count(*) FROM customer WHERE customer_id = 'R01-C000001'"));
        assertNotNull(LocalTestDb.text(localB, "SELECT last_synced_at FROM register_state WHERE register_id = 'R02'"));
        assertEquals(new SqliteItemRepository(localB).findProduct("P-1001").orElseThrow().getPrice(), Money.ofCents(8999));
    }

    @Test
    void aSecondCopyChangesWhatChangedInTheStoreDatabaseAndNothingElse() {
        syncB.copyMasterDataDown();
        StoreTestDb.exec("UPDATE product SET price_cents = 9500, stock_level = 1 WHERE item_id = 'P-1001'");
        StoreTestDb.exec("UPDATE settings SET setting_value = '12' WHERE setting_key = 'employee_list_max_age_hours'");
        StoreTestDb.exec("UPDATE item SET status = 'UNDER_MAINTENANCE' WHERE serial_number = 'KY-0002'");
        assertTrue(syncB.copyMasterDataDown().isOk());
        assertEquals(3, LocalTestDb.count(localB, "SELECT count(*) FROM product"));
        assertEquals(9500, LocalTestDb.count(localB, "SELECT price_cents FROM product WHERE item_id = 'P-1001'"));
        assertEquals(1, LocalTestDb.count(localB, "SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals("12", LocalTestDb.text(localB, "SELECT setting_value FROM settings WHERE setting_key = 'employee_list_max_age_hours'"));
        assertEquals("UNDER_MAINTENANCE", LocalTestDb.text(localB, "SELECT status FROM item WHERE serial_number = 'KY-0002'"));
    }

    @Test
    void aCopyDoesNotUndoASaleOrARentalThatIsNotSentYet() {
        startRegisterB();
        saveB(saleB("R02-000001", "P-1001", 3));                     // 4 - 3 = 1 in the local copy
        Rental rental = rentalB("R02-000002", "KY-0002");
        repoB.saveCompleted(rental, rental.createAccountingRecord());
        assertTrue(syncB.copyMasterDataDown().isOk());                // the store database still says 4 and AVAILABLE
        assertEquals(1, LocalTestDb.count(localB, "SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals("RENTED", LocalTestDb.text(localB, "SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertTrue(syncB.copyMasterDataDown().isOk());                // now the store database knows them
        assertEquals(1, LocalTestDb.count(localB, "SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals("RENTED", LocalTestDb.text(localB, "SELECT status FROM item WHERE serial_number = 'KY-0002'"));
    }

    @Test
    void aCopyWhenTheStoreDatabaseIsDownChangesNothing() {
        syncB.copyMasterDataDown();
        down.set(true);
        SyncResult result = syncB.copyMasterDataDown();
        assertEquals(SyncResult.Status.NOT_AVAILABLE, result.status());
        assertFalse(result.isOk());
        assertNotNull(result.message());
        assertEquals(3, LocalTestDb.count(localB, "SELECT count(*) FROM product"));
    }

    // ---- records up ----

    @Test
    void recordsThatTheStoreDatabaseHasAlreadyAreSentAgainWithoutChangingAnything() {
        SyncResult result = syncA.sendWaitingRecordsUp();
        assertEquals(SyncResult.Status.OK, result.status());
        assertEquals(2, result.count());
        assertEquals(0, LocalTestDb.count(localA, "SELECT count(*) FROM store_sync_list WHERE sent_at IS NULL"));
        assertEquals(2, StoreTestDb.count("SELECT count(*) FROM pos_transaction"));
        assertEquals(4, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));    // not reduced a second time
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM stock_difference"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM sync_conflict"));
        assertEquals(0, syncA.sendWaitingRecordsUp().count());                                               // nothing is waiting
    }

    @Test
    void sendsASaleAndReducesTheStockLevelByItsQuantity() {
        startRegisterB();
        saveB(saleB("R02-000001", "P-1001", 3));
        SyncResult result = syncB.sendWaitingRecordsUp();
        assertEquals(SyncResult.Status.OK, result.status());
        assertEquals(2, result.count());                                 // the session and the sale
        assertEquals("SALE", StoreTestDb.text("SELECT type FROM pos_transaction WHERE transaction_id = 'R02-000001'"));
        assertEquals("R02-S0001", StoreTestDb.text("SELECT session_id FROM pos_transaction WHERE transaction_id = 'R02-000001'"));
        assertEquals(3, StoreTestDb.count("SELECT quantity FROM sale_line WHERE transaction_id = 'R02-000001'"));
        assertEquals(1, StoreTestDb.count("SELECT count(*) FROM payment WHERE transaction_id = 'R02-000001'"));
        assertEquals(1, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM stock_difference"));
        assertEquals(0, LocalTestDb.count(localB, "SELECT count(*) FROM store_sync_list WHERE sent_at IS NULL"));
    }

    @Test
    void theStockLevelGoesToZeroAndTheMissingQuantityIsRecordedForTheStoreManager() {
        startRegisterB();
        StoreTestDb.exec("UPDATE product SET stock_level = 2 WHERE item_id = 'P-1001'");      // another register sold meanwhile
        saveB(saleB("R02-000001", "P-1001", 5));                            // the local copy had 4
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals(0, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        Page<StockDifference> page = syncA.listStockDifferences(10, 0);
        assertEquals(1, page.items().size());
        StockDifference d = page.items().get(0);
        assertEquals("P-1001", d.itemID());
        assertEquals("Tent 2 persons", d.productName());
        assertEquals("R02", d.registerID());
        assertEquals("R02-000001", d.transactionID());
        assertEquals(3, d.missingQuantity());
        assertTrue(d.differenceID() > 0);
        assertNotNull(d.recordedAt());
        StoreTestDb.exec("UPDATE stock_difference SET is_checked = TRUE");
        assertTrue(syncA.listStockDifferences(10, 0).items().isEmpty());
    }

    @Test
    void sendsAReturnOfASaleOfAnotherRegisterAndPutsAResellableItemBackInStock() {
        startRegisterB();
        Sale original = assertInstanceOf(Sale.class, syncB.findTransaction("R01-000001").transaction());
        Return ret = new Return("R02-000001");
        ret.setSale(original, syncB.returnedQuantities("R01-000001").quantities());
        ret.addLineItem("P-1001", 1, ItemCondition.RESELLABLE);
        ret.addRefund(RefundOutcome.cashPaid(true));
        ret.setDateTime(NOW);
        repoB.saveCompleted(ret, ret.complete());
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals("R01-000001", StoreTestDb.text("SELECT original_transaction_id FROM pos_transaction WHERE transaction_id = 'R02-000001'"));
        assertEquals("RESELLABLE", StoreTestDb.text("SELECT condition FROM return_line WHERE transaction_id = 'R02-000001'"));
        assertEquals(5, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals("CASH_PAID", StoreTestDb.text("SELECT status FROM refund_status WHERE refund_id = 'R02-000001-R' AND status_no = 1"));
        assertEquals(Map.of(1, 1), syncA.returnedQuantities("R01-000001").quantities());
    }

    @Test
    void aDamagedItemIsNotPutBackInStockAtTheStoreDatabase() {
        startRegisterB();
        Sale original = assertInstanceOf(Sale.class, syncB.findTransaction("R01-000001").transaction());
        Return ret = new Return("R02-000001");
        ret.setSale(original, Map.of());
        ret.addLineItem("P-1002", 1, ItemCondition.DAMAGED);
        ret.addRefund(RefundOutcome.cashPaid(true));
        ret.setDateTime(NOW);
        repoB.saveCompleted(ret, ret.complete());
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals(10, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1002'"));
    }

    @Test
    void sendsARentalWithItsCustomerAndTheItemIsRentedAndTheHoldIsGone() {
        startRegisterB();
        assertEquals(HoldResult.HELD, syncB.putHold("KY-0002", "R02-000001"));
        Rental rental = rentalB("R02-000001", "KY-0002");
        repoB.saveCompleted(rental, rental.createAccountingRecord());
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals("RENTED", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM item_hold WHERE serial_number = 'KY-0002'"));
        assertEquals(1, StoreTestDb.count("SELECT count(*) FROM customer WHERE customer_id = 'R02-C000001'"));
        assertEquals("R02-C000001", StoreTestDb.text("SELECT customer_id FROM pos_transaction WHERE transaction_id = 'R02-000001'"));
        assertEquals("2026-12-07", StoreTestDb.text("SELECT due_date::text FROM rental_line WHERE transaction_id = 'R02-000001'"));
        assertEquals(10000, StoreTestDb.count("SELECT deposit_cents FROM rental_line WHERE transaction_id = 'R02-000001'"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM sync_conflict"));
        // and the other registers see the open rental
        assertEquals(RentalsResult.Status.FOUND, syncA.findOpenRentalsOfCustomer("R02-C000001").status());
    }

    @Test
    void aCardPaymentAndTheLaterStatusOfAPendingRefundAreSent() {
        startRegisterB();
        Sale sale = saleB("R02-000001", "P-1001", 1, true);
        saveB(sale);
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals("CREDIT_CARD", StoreTestDb.text("SELECT tender FROM payment WHERE transaction_id = 'R02-000001'"));
        assertEquals("4242", StoreTestDb.text("SELECT card_last4 FROM payment WHERE transaction_id = 'R02-000001'"));

        Return ret = new Return("R02-000002");
        ret.setSale(sale, Map.of());
        ret.addLineItem("P-1001", 1, ItemCondition.RESELLABLE);
        ret.addRefund(RefundOutcome.pending());
        ret.setDateTime(NOW);
        repoB.saveCompleted(ret, ret.complete());
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals("PENDING", StoreTestDb.text("SELECT status FROM refund_status WHERE refund_id = 'R02-000002-R' AND status_no = 1"));

        repoB.addRefundStatus("R02-000002-R", RefundState.CARD_REFUNDED, "REF-9");
        SyncResult result = syncB.sendWaitingRecordsUp();
        assertEquals(1, result.count());
        assertEquals(2, StoreTestDb.count("SELECT count(*) FROM refund_status WHERE refund_id = 'R02-000002-R'"));
        assertEquals("CARD_REFUNDED", StoreTestDb.text("SELECT status FROM refund_status WHERE refund_id = 'R02-000002-R' AND status_no = 2"));
        assertEquals(0, syncB.sendWaitingRecordsUp().count());
    }

    @Test
    void theSessionIsSentWhenItOpensAndAgainWhenItCloses() {
        startRegisterB();
        assertEquals(1, syncB.sendWaitingRecordsUp().count());
        assertNull(StoreTestDb.text("SELECT end_time::text FROM cashier_session WHERE session_id = 'R02-S0001'"));
        CashierSession session = new CashierSession("R02-S0001", CASHIER, NOW, Money.ofCents(20000));
        session.recordClosingCash(Money.ofCents(18800));                       // 12.00 short: to review
        assertTrue(session.close(NOW.plusSeconds(3600)));
        new SqliteSessionRepository(localB, "R02").close(session);
        assertEquals(1, syncB.sendWaitingRecordsUp().count());
        assertEquals(18800, StoreTestDb.count("SELECT closing_cash_cents FROM cashier_session WHERE session_id = 'R02-S0001'"));
        assertEquals(-1200, StoreTestDb.count("SELECT difference_cents FROM cashier_session WHERE session_id = 'R02-S0001'"));
        assertEquals("R02-S0001", syncA.listSessionsToReview(10, 0).items().get(0).sessionID());
    }

    @Test
    void aSessionThatAStoreManagerReviewedIsNotChangedByASecondSending() {
        startRegisterB();
        CashierSession session = new CashierSession("R02-S0001", CASHIER, NOW, Money.ofCents(20000));
        session.recordClosingCash(Money.ofCents(18800));
        session.close(NOW.plusSeconds(3600));
        new SqliteSessionRepository(localB, "R02").close(session);
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals(StoreResult.OK, syncA.recordSessionReview("R02-S0001", "E-200", "Counted again"));
        localB.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT INTO store_sync_list (kind, record_id, queued_at) VALUES ('SESSION', 'R02-S0001', ?)", NOW));
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals(SessionLookup.NOT_TO_REVIEW, syncA.findSessionToReview("R02-S0001"));
        assertEquals("E-200", StoreTestDb.text("SELECT reviewed_by FROM cashier_session WHERE session_id = 'R02-S0001'"));
    }

    @Test
    void theRecordsAreSentInTheOrderTheyWereMade() {
        startRegisterB();
        saveB(saleB("R02-000001", "P-1001", 1));
        saveB(saleB("R02-000002", "P-1001", 1));
        assertEquals(3, syncB.sendWaitingRecordsUp().count());
        assertEquals(2, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals(3, LocalTestDb.count(localB, "SELECT count(*) FROM store_sync_list WHERE sent_at IS NOT NULL"));
        assertTrue(LocalTestDb.text(localB, "SELECT sent_at FROM store_sync_list ORDER BY seq LIMIT 1").endsWith("Z"));
    }

    @Test
    void whenTheStoreDatabaseIsDownTheRecordsWaitAndNothingIsLost() {
        startRegisterB();
        saveB(saleB("R02-000001", "P-1001", 1));
        down.set(true);
        SyncResult result = syncB.sendWaitingRecordsUp();
        assertEquals(SyncResult.Status.NOT_AVAILABLE, result.status());
        assertEquals(0, result.count());
        assertEquals(2, LocalTestDb.count(localB, "SELECT count(*) FROM store_sync_list WHERE sent_at IS NULL"));
        down.set(false);
        assertEquals(2, syncB.sendWaitingRecordsUp().count());
        assertEquals(1, StoreTestDb.count("SELECT count(*) FROM pos_transaction WHERE transaction_id = 'R02-000001'"));
    }

    @Test
    void aRecordThatTheStoreDatabaseRefusesStaysFirstAndBlocksTheOnesAfterIt() {
        startRegisterB();
        saveB(saleB("R02-000001", "P-1001", 1));
        // a return of a sale that is not in the store database (its register has not sent it yet)
        Sale unknown = saleB("R03-000001", "P-1002", 1);
        Return ret = new Return("R02-000002");
        ret.setSale(unknown, Map.of());
        ret.addLineItem("P-1002", 1, ItemCondition.RESELLABLE);
        ret.addRefund(RefundOutcome.cashPaid(true));
        ret.setDateTime(NOW);
        repoB.saveCompleted(ret, ret.complete());
        saveB(saleB("R02-000003", "P-1001", 1));

        SyncResult first = syncB.sendWaitingRecordsUp();
        assertEquals(SyncResult.Status.FAILED, first.status());
        assertEquals(2, first.count());                                   // the session and the first sale
        assertTrue(first.message().contains("R02-000002"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM pos_transaction WHERE transaction_id IN ('R02-000002', 'R02-000003')"));
        assertEquals(2, LocalTestDb.count(localB, "SELECT count(*) FROM store_sync_list WHERE sent_at IS NULL"));
        assertEquals(3, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));   // only the first sale

        // the sale of the other register arrives: the refused record goes through, then the one after it
        StoreTestDb.exec("INSERT INTO cashier_session (session_id, register_id, employee_id, start_time, opening_cash_cents, to_review,"
                + " is_interrupted) VALUES ('R03-S0001', 'R03x', 'E-100', now(), 0, FALSE, FALSE)".replace("'R03x'", "'R02'"));
        StoreTestDb.exec("INSERT INTO pos_transaction (transaction_id, type, session_id, created_at, subtotal_cents, tax_cents, total_cents,"
                + " is_complete, tax_to_correct) VALUES ('R03-000001', 'SALE', 'R03-S0001', now(), 0, 0, 0, TRUE, FALSE)");
        StoreTestDb.exec("INSERT INTO sale_line (transaction_id, line_no, item_id, quantity, unit_price_cents, tax_cents) VALUES"
                + " ('R03-000001', 1, 'P-1002', 1, 3450, 285)");
        SyncResult second = syncB.sendWaitingRecordsUp();
        assertEquals(SyncResult.Status.OK, second.status());
        assertEquals(2, second.count());
        assertEquals(2, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
    }

    @Test
    void aSendWhenNothingWaitsIsOk() {
        syncB.copyMasterDataDown();
        SyncResult result = syncB.sendWaitingRecordsUp();
        assertTrue(result.isOk());
        assertEquals(0, result.count());
        assertNull(result.message());
    }

    // ---- rental returns ----

    private CompletedRentalReturn rentalReturnOf(SqliteTransactionRepository repo, String rentalID, String id, ItemCondition condition) {
        Rental rental = assertInstanceOf(Rental.class, repo.find(rentalID).orElseThrow());
        return new CompletedRentalReturn(id, NOW.plusSeconds(600), rental.lines().get(0), condition);
    }

    private static void save(SqliteTransactionRepository repo, CompletedRentalReturn rr) {
        repo.saveCompleted(rr, rr.createAccountingRecord());
    }

    @Test
    void sendsARentalReturnAndTheItemIsAvailableAgainAndNoLongerRented() {
        SqliteTransactionRepository repoA = new SqliteTransactionRepository(localA, "R01");
        CompletedRentalReturn rr = rentalReturnOf(repoA, "R01-000002", "R01-000003", ItemCondition.UNDAMAGED)
                .late(1, Money.ofCents(2500), Money.ofCents(206))
                .amounts(Money.ofCents(2706), Money.ofCents(7294), new com.newera.pos.domain.payments.Refund(
                        com.newera.pos.domain.payments.TenderType.CASH, Money.ofCents(7294), RefundState.CASH_PAID, null));
        save(repoA, rr);
        SyncResult result = syncA.sendWaitingRecordsUp();
        assertEquals(SyncResult.Status.OK, result.status());
        assertEquals("RENTAL_RETURN", StoreTestDb.text("SELECT type FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals("R01-000002", StoreTestDb.text("SELECT rental_transaction_id FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(2500, StoreTestDb.count("SELECT late_fee_cents FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(7294, StoreTestDb.count("SELECT amount_cents FROM refund WHERE refund_id = 'R01-000003-R'"));
        assertEquals("CASH_PAID", StoreTestDb.text("SELECT status FROM refund_status WHERE refund_id = 'R01-000003-R'"));
        assertEquals("AVAILABLE", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        assertEquals(RentalResult.Status.NOT_FOUND, syncB.findOpenRentalOfItem("KY-0001").status());
        assertEquals(RentalsResult.Status.NOT_FOUND, syncB.findOpenRentalsOfCustomer("R01-C000001").status());
        assertEquals(0, syncA.sendWaitingRecordsUp().count());
    }

    @Test
    void aDamagedItemIsUnderMaintenanceInTheStoreDatabase() {
        SqliteTransactionRepository repoA = new SqliteTransactionRepository(localA, "R01");
        save(repoA, rentalReturnOf(repoA, "R01-000002", "R01-000003", ItemCondition.DAMAGED)
                .damaged("Crack in the hull", Money.ofCents(4000), MANAGER).amounts(Money.ZERO, Money.ofCents(6000), null));
        assertTrue(syncA.sendWaitingRecordsUp().isOk());
        assertEquals("UNDER_MAINTENANCE", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        assertEquals("Crack in the hull", StoreTestDb.text("SELECT damage_note FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals("E-200", StoreTestDb.text("SELECT confirmed_by FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
    }

    @Test
    void aRentalReturnOfAnotherRegistersRentalIsSentOnceThatRentalIsInTheStoreDatabase() {
        startRegisterB();
        Rental other = assertInstanceOf(Rental.class, syncB.findTransaction("R01-000002").transaction());
        CompletedRentalReturn rr = new CompletedRentalReturn("R02-000001", NOW.plusSeconds(600), other.lines().get(0), ItemCondition.UNDAMAGED);
        save(repoB, rr);
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals("R02-S0001", StoreTestDb.text("SELECT session_id FROM pos_transaction WHERE transaction_id = 'R02-000001'"));
        assertEquals("R01-000002", StoreTestDb.text("SELECT rental_transaction_id FROM rental_return_line WHERE transaction_id = 'R02-000001'"));
        assertEquals("AVAILABLE", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));
    }

    @Test
    void theItemStaysRentedWhenAnotherRentalOfItIsStillOpen() {
        rentTheSameItemAtR02();                                            // R01-000002 and R02-000001 are open
        save(repoB, rentalReturnOf(repoB, "R02-000001", "R02-000002", ItemCondition.UNDAMAGED));
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals("RENTED", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        assertEquals("R01-000002", syncB.findOpenRentalOfItem("KY-0001").rental().transactionID());
    }

    // ---- two rentals of the same item ----

    /** R02 rents KY-0001 offline (its copy says AVAILABLE), while R01 already has it rented in the store database. */
    private void rentTheSameItemAtR02() {
        StoreTestDb.exec("UPDATE item SET status = 'AVAILABLE' WHERE serial_number = 'KY-0001'");
        StoreTestDb.exec("DELETE FROM item_hold");
        startRegisterB();
        StoreTestDb.exec("UPDATE item SET status = 'RENTED' WHERE serial_number = 'KY-0001'");
        Rental rental = rentalB("R02-000001", "KY-0001");
        repoB.saveCompleted(rental, rental.createAccountingRecord());
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
    }

    @Test
    void aSecondOpenRentalOfAnItemIsStoredAndRecordedAsAConflict() {
        rentTheSameItemAtR02();
        assertEquals(1, StoreTestDb.count("SELECT count(*) FROM pos_transaction WHERE transaction_id = 'R02-000001'"));
        assertEquals("C-R02-000001-1", StoreTestDb.text("SELECT conflict_id FROM sync_conflict"));
        Page<RentalConflict> page = syncA.listRentalConflicts(10, 0);
        assertEquals(1, page.items().size());
        RentalConflict conflict = page.items().get(0);
        assertEquals("KY-0001", conflict.serialNumber());
        assertEquals("R02-000001", conflict.transactionID());
        assertEquals("R01-000002", conflict.otherTransactionID());
        assertNotNull(conflict.foundAt());
    }

    @Test
    void theStoreManagerResolvesAConflictWithANewRentalReturnAndAFullRefundOfTheLaterRental() {
        rentTheSameItemAtR02();
        assertEquals(StoreResult.OK, syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "Customer of R01 has the kayak").status());
        assertEquals("RENTAL_RETURN", StoreTestDb.text("SELECT type FROM pos_transaction WHERE transaction_id = 'R02-000001-X'"));
        assertEquals("CONFLICT", StoreTestDb.text("SELECT condition FROM rental_return_line WHERE transaction_id = 'R02-000001-X'"));
        assertEquals("R02-000001", StoreTestDb.text("SELECT rental_transaction_id FROM rental_return_line WHERE transaction_id = 'R02-000001-X'"));
        assertEquals("E-200", StoreTestDb.text("SELECT confirmed_by FROM rental_return_line WHERE transaction_id = 'R02-000001-X'"));
        assertEquals(7500 + 619 + 10000, StoreTestDb.count("SELECT amount_cents FROM refund WHERE refund_id = 'R02-000001-X-R'"));
        assertEquals("CASH", StoreTestDb.text("SELECT tender FROM refund WHERE refund_id = 'R02-000001-X-R'"));
        assertEquals("CASH_PAID", StoreTestDb.text("SELECT status FROM refund_status WHERE refund_id = 'R02-000001-X-R'"));
        assertEquals("E-200", StoreTestDb.text("SELECT approved_by FROM refund_status WHERE refund_id = 'R02-000001-X-R'"));
        assertEquals("R01-000002", StoreTestDb.text("SELECT kept_transaction_id FROM sync_conflict"));
        assertEquals("E-200", StoreTestDb.text("SELECT resolved_by FROM sync_conflict"));
        assertEquals("Customer of R01 has the kayak", StoreTestDb.text("SELECT resolution_reason FROM sync_conflict"));
        assertEquals("RENTED", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));      // R01 still has it
        assertEquals(2, StoreTestDb.count("SELECT count(*) FROM pos_transaction WHERE type = 'RENTAL'"));         // originals stay
        assertTrue(syncA.listRentalConflicts(10, 0).items().isEmpty());
        assertEquals(RentalResult.Status.FOUND, syncB.findOpenRentalOfItem("KY-0001").status());
        assertEquals("R01-000002", syncB.findOpenRentalOfItem("KY-0001").rental().transactionID());
    }

    @Test
    void aConflictIsResolvedOnlyOnce() {
        rentTheSameItemAtR02();
        assertEquals(StoreResult.OK, syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "Reason").status());
        assertEquals(StoreResult.NOT_TO_REVIEW, syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "Again").status());
        assertEquals(StoreResult.NOT_TO_REVIEW, syncA.resolveRentalConflict("C-9999", "E-200", "Unknown").status());
        assertEquals(1, StoreTestDb.count("SELECT count(*) FROM pos_transaction WHERE type = 'RENTAL_RETURN'"));
        down.set(true);
        assertEquals(StoreResult.NOT_AVAILABLE, syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "Down").status());
    }

    // TC-UC4-204: one rental with two conflicts is closed once, and the second conflict can still be resolved
    @Test
    void aRentalWithTwoConflictsIsClosedOnceAndTheSecondConflictCanStillBeResolved() {
        rentBothKayaksAtBothRegisters();
        assertEquals(2, syncA.listRentalConflicts(10, 0).items().size());
        assertEquals(StoreResult.OK, syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "R01 has both kayaks").status());
        assertEquals(StoreResult.OK, syncA.resolveRentalConflict("C-R02-000001-2", "E-200", "R01 has both kayaks").status());
        assertTrue(syncA.listRentalConflicts(10, 0).items().isEmpty());
        assertEquals(1, StoreTestDb.count("SELECT count(*) FROM pos_transaction WHERE transaction_id LIKE '%-X'"));
        assertEquals(2, StoreTestDb.count("SELECT count(*) FROM rental_return_line WHERE transaction_id = 'R02-000001-X'"));
        assertEquals(2 * 18119, StoreTestDb.count("SELECT sum(amount_cents) FROM refund WHERE transaction_id = 'R02-000001-X'"));
    }

    // TC-UC4-201: the closing of a rental conflict and its Accounting record are saved at the register of the store manager (IR-06, AD-06)
    @Test
    void theClosingOfTheRentalIsSavedAtTheRegisterOfTheStoreManagerWithItsAccountingRecord() {
        rentTheSameItemAtR02();
        localA.inTransaction(c -> SqliteDatabase.update(c, "DELETE FROM accounting_queue"));                  // the records of the test data
        assertEquals(StoreResult.OK, syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "R01 has the kayak").status());
        assertEquals("R01-S0001", StoreTestDb.text("SELECT session_id FROM pos_transaction WHERE transaction_id = 'R02-000001-X'"));
        assertEquals("R01-S0001", LocalTestDb.text(localA, "SELECT session_id FROM pos_transaction WHERE transaction_id = 'R02-000001-X'"));

        AccountingRecord record = new SqliteAccountingQueue(localA).takeFirst().orElseThrow().record();
        assertEquals("R02-000001-X", record.getTransactionID());
        assertEquals("RETURN", record.getType());                          // the amounts of the rental are given back
        assertEquals(Money.ofCents(7500), record.getSubtotal());
        assertEquals(Money.ofCents(619), record.getTax());
        assertEquals(Money.ofCents(18119), record.getTotal());
        // the store database has the rows already: they do not go up again
        assertEquals(0, LocalTestDb.count(localA, "SELECT count(*) FROM store_sync_list WHERE record_id LIKE 'R02-000001-X%'"));
        assertEquals("RENTAL", new SqliteTransactionRepository(localA, "R01").lastReceipt().orElseThrow().getType());   // it has no receipt
    }

    // TC-UC4-202: without the Accounting record nothing is saved and the conflict stays open (DR-13)
    @Test
    void whenTheRegisterCannotSaveTheAccountingRecordTheConflictStaysOpen() {
        rentTheSameItemAtR02();
        localA.inTransaction(c -> SqliteDatabase.update(c, "DELETE FROM accounting_queue"));                  // the records of the test data
        localA.inTransaction(c -> SqliteDatabase.update(c, "ALTER TABLE accounting_queue RENAME TO accounting_queue_away"));
        assertThrows(RuntimeException.class, () -> syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "Reason"));
        assertEquals(1, syncA.listRentalConflicts(10, 0).items().size());
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM pos_transaction WHERE transaction_id = 'R02-000001-X'"));

        localA.inTransaction(c -> SqliteDatabase.update(c, "ALTER TABLE accounting_queue_away RENAME TO accounting_queue"));
        assertEquals(StoreResult.OK, syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "Reason").status());
        assertEquals(1, LocalTestDb.count(localA, "SELECT count(*) FROM accounting_queue"));
    }

    // TC-UC4-203: a rental that was returned meanwhile is not refunded again
    @Test
    void aConflictOfARentalThatWasReturnedMeanwhileIsResolvedWithoutARefund() {
        rentTheSameItemAtR02();
        localA.inTransaction(c -> SqliteDatabase.update(c, "DELETE FROM accounting_queue"));                  // the records of the test data
        save(repoB, rentalReturnOf(repoB, "R02-000001", "R02-000002", ItemCondition.UNDAMAGED));
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
        assertEquals(StoreResult.OK, syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "Returned already").status());
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM pos_transaction WHERE transaction_id = 'R02-000001-X'"));
        assertTrue(new SqliteAccountingQueue(localA).takeFirst().isEmpty());
    }

    // TC-UC4-205: the register of the closed rental finds the rental that keeps the item after the next copy
    @Test
    void theRegisterOfTheClosedRentalFindsTheOtherRentalAfterTheNextCopy() {
        rentTheSameItemAtR02();
        assertEquals("R02-000001", repoB.findOpenRentalOfItem("KY-0001").orElseThrow().transactionID());
        syncA.resolveRentalConflict("C-R02-000001-1", "E-200", "R01 has the kayak");
        assertTrue(syncB.copyMasterDataDown().isOk());
        assertTrue(repoB.findOpenRentalOfItem("KY-0001").isEmpty());
        assertEquals("R01-000002", syncB.findOpenRentalOfItem("KY-0001").rental().transactionID());
    }

    // TC-UC5-28: a rental of R01 returned at R02 is closed at R01 too, so it cannot be returned twice (AD-05, FR-57)
    @Test
    void aRentalReturnedAtAnotherRegisterIsClosedInTheLocalCopyToo() {
        startRegisterB();
        Rental other = assertInstanceOf(Rental.class, syncB.findTransaction("R01-000002").transaction());
        save(repoB, new CompletedRentalReturn("R02-000001", NOW.plusSeconds(600), other.lines().get(0), ItemCondition.UNDAMAGED));
        assertTrue(syncB.sendWaitingRecordsUp().isOk());

        SqliteTransactionRepository repoA = new SqliteTransactionRepository(localA, "R01");
        assertTrue(syncA.copyMasterDataDown().isOk());
        assertTrue(repoA.findOpenRentalOfItem("KY-0001").isEmpty());
        assertEquals("R01-000002", repoA.lastReceipt().orElseThrow().getNumber());        // not the one of R02
        assertEquals(0, LocalTestDb.count(localA, "SELECT count(*) FROM store_sync_list WHERE record_id = 'R02-000001'"));
        assertTrue(syncA.copyMasterDataDown().isOk());                                    // a second copy changes nothing
        assertEquals(1, LocalTestDb.count(localA, "SELECT count(*) FROM rental_return_line"));
    }

    private void rentBothKayaksAtBothRegisters() {
        StoreTestDb.exec("INSERT INTO rental_line (transaction_id, line_no, serial_number, rental_period_days, rental_fee_cents, fee_tax_cents,"
                + " due_date, deposit_cents) VALUES ('R01-000002', 2, 'KY-0002', 3, 7500, 619, '2026-12-06', 10000)");
        StoreTestDb.exec("UPDATE item SET status = 'AVAILABLE'");
        startRegisterB();
        Rental rental = new Rental("R02-000001", NOW);
        rental.registerNewCustomer(repoB.nextCustomerID());
        rental.addLine(itemsB.findItem("KY-0001").orElseThrow());
        rental.addLine(itemsB.findItem("KY-0002").orElseThrow());
        rental.setPeriod(1, 3);
        rental.setPeriod(2, 3);
        rental.setTax(List.of(new LineTax(1, Money.ofCents(619)), new LineTax(2, Money.ofCents(619))));
        rental.complete();
        rental.setPayment(new CashPayment(rental.getTotal(), NOW, Money.ofCents(50000)));
        repoB.saveCompleted(rental, rental.createAccountingRecord());
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
    }
}
