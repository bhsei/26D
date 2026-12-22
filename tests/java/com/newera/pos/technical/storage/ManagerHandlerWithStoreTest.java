package com.newera.pos.technical.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.CatalogImportResult;
import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.ManagerHandler;
import com.newera.pos.application.NotApprovedException;
import com.newera.pos.application.ReviewResult;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.SessionToReview;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.domain.store.Store;
import com.newera.pos.technical.external.stub.CatalogSourceStub;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.external.stub.PaymentServiceStub;
import com.newera.pos.technical.logging.EventLog;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Integration tests (W15): the real {@link ManagerHandler} of the store manager with the real {@link JdbcStoreDatabaseSync}
 * and a real PostgreSQL (skipped when there is none, see {@link StoreTestDb}). The tests of {@code JdbcStoreDatabaseSyncTest}
 * show that the storage works; these show that the operations of the store manager use it correctly: the checks of the
 * handler (manager, reason, rented item) happen before anything is written, and what is written is what the store database
 * holds afterwards. The store manager is E-200 with the PIN 9999 and the cashier E-100 with the PIN 1234 (HR stub).
 */
class ManagerHandlerWithStoreTest {

    private static final String MANAGER = "E-200";
    private static final String PIN = "9999";

    private final AtomicBoolean down = new AtomicBoolean(false);
    private SqliteDatabase local;
    private JdbcStoreDatabaseSync sync;
    private ManagerHandler handler;

    @BeforeEach
    void setUp() {
        StoreTestDb.reset();
        JdbcStoreDatabaseSync.ConnectionSource real = StoreTestDb.registerConnections();
        JdbcStoreDatabaseSync.ConnectionSource source = () -> {
            if (down.get()) {
                throw new SQLException("The store database is down", "08001");
            }
            return real.open();
        };
        local = LocalTestDb.withTestData();
        sync = new JdbcStoreDatabaseSync(source, local, "R01");
        EventLog log = new EventLog();
        ManagerApproval approval = new ManagerApproval(new HRSystemStub(), new SqliteEmployeeList(local, "R01"), new Store("NewEra"));
        handler = new ManagerHandler(approval, sync, new SqliteItemRepository(local), new SqliteEmployeeList(local, "R01"),
                new SqliteAccountingQueue(local), new CatalogSourceStub(), new SqliteSettingsRepository(local),
                new SqliteTransactionRepository(local, "R01"), new PaymentServiceStub(), log);
    }

    @AfterEach
    void tearDown() {
        if (local != null) {
            local.close();
        }
    }

    // ---- holds ----

    // AD-05: the holds are listed oldest first; a hold of an item that is rented is refused (409), an old hold is removed
    @Test
    void anOldHoldIsRemovedButTheHoldOfARentedItemIsNot() {
        assertEquals(HoldResult.HELD, sync.putHold("KY-0002", "R01-000009"));        // KY-0001 has the hold of its open rental

        Page<ItemHold> holds = handler.listHolds(MANAGER, PIN, 10, 0);
        assertEquals(Page.Status.OK, holds.status());
        assertEquals(List.of("KY-0001", "KY-0002"), holds.items().stream().map(ItemHold::serialNumber).toList());

        assertThrows(IllegalStateException.class, () -> handler.removeHold("KY-0001", MANAGER, PIN, "Crashed register"));
        assertEquals(1, StoreTestDb.count("SELECT count(*) FROM item_hold WHERE serial_number = 'KY-0001'"));

        assertEquals(StoreResult.OK, handler.removeHold("KY-0002", MANAGER, PIN, "Crashed register"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM item_hold WHERE serial_number = 'KY-0002'"));
        assertEquals(StoreResult.NOT_TO_REVIEW, handler.removeHold("KY-0002", MANAGER, PIN, "Again"));
    }

    // ---- default tax rate ----

    // FR-69, IR-05: the rate is written to the store database and reaches the register with the next copy of the master data
    @Test
    void theDefaultTaxRateIsWrittenToTheStoreDatabaseAndComesDownToTheRegister() {
        assertEquals(StoreResult.OK, handler.changeDefaultTaxRate(new BigDecimal("0.085"), MANAGER, PIN));
        assertEquals("0.085", StoreTestDb.text("SELECT setting_value FROM settings WHERE setting_key = 'default_tax_rate'"));

        assertTrue(sync.copyMasterDataDown().isOk());
        assertEquals(0, new BigDecimal("0.085").compareTo(new SqliteSettingsRepository(local).current().defaultTaxRate()));
    }

    // NFR-07: a wrong PIN, a cashier, or a rate that is not a fraction change nothing in the store database
    @Test
    void aWrongPinAnEmployeeThatIsNotAManagerOrAWrongRateChangeNothing() {
        int before = StoreTestDb.count("SELECT count(*) FROM settings WHERE setting_key = 'default_tax_rate'");

        assertThrows(NotApprovedException.class, () -> handler.changeDefaultTaxRate(new BigDecimal("0.085"), MANAGER, "0000"));
        assertThrows(NotApprovedException.class, () -> handler.changeDefaultTaxRate(new BigDecimal("0.085"), "E-100", "1234"));
        assertThrows(IllegalArgumentException.class, () -> handler.changeDefaultTaxRate(new BigDecimal("8.5"), MANAGER, PIN));

        assertEquals(before, StoreTestDb.count("SELECT count(*) FROM settings WHERE setting_key = 'default_tax_rate'"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM settings WHERE setting_key = 'default_tax_rate' AND setting_value = '0.085'"));
    }

    // ---- sessions to review (Contract 29, issue #73) ----

    @Test
    void aSessionIsReviewedOnceAndAWrongSessionIDIsNotFound() {
        StoreTestDb.exec("UPDATE cashier_session SET to_review = TRUE, end_time = now(), difference_cents = -1200 WHERE session_id = 'R01-S0001'");

        Page<SessionToReview> page = handler.listSessionsToReview(MANAGER, PIN, 10, 0);
        assertEquals(List.of("R01-S0001"), page.items().stream().map(SessionToReview::sessionID).toList());

        assertEquals(ReviewResult.NOT_FOUND, handler.confirmSessionReview("R01-S9999", MANAGER, PIN, "Counted again"));
        assertEquals(ReviewResult.INVALID_REASON, handler.confirmSessionReview("R01-S0001", MANAGER, PIN, " "));
        assertEquals(ReviewResult.NOT_APPROVED, handler.confirmSessionReview("R01-S0001", MANAGER, "0000", "Counted again"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM cashier_session WHERE reviewed_by IS NOT NULL"));

        assertEquals(ReviewResult.OK, handler.confirmSessionReview("R01-S0001", MANAGER, PIN, "Counted again"));
        assertEquals(MANAGER, StoreTestDb.text("SELECT reviewed_by FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals("Counted again", StoreTestDb.text("SELECT review_reason FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals(ReviewResult.NOT_TO_REVIEW, handler.confirmSessionReview("R01-S0001", MANAGER, PIN, "Too late"));
        assertTrue(handler.listSessionsToReview(MANAGER, PIN, 10, 0).items().isEmpty());
    }

    // ---- catalog import (IR-17) ----

    // the export file goes through the Catalog Source stub into the store database; the same file is not imported twice
    @Test
    void theCatalogIsImportedOnceAndTheStockAndTheRentedStatusAreKept() throws Exception {
        Path file = Path.of(ManagerHandlerWithStoreTest.class.getResource("/catalog/catalog-export.json").toURI());

        CatalogImportResult first = handler.importCatalog(file, MANAGER, PIN);
        assertEquals(CatalogImportResult.Status.IMPORTED, first.status());
        assertEquals(3, first.products());
        assertEquals(4, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));         // the file has no stock
        assertEquals("RENTED", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));    // the file says AVAILABLE

        assertTrue(sync.copyMasterDataDown().isOk());
        assertEquals(CatalogImportResult.Status.NO_NEW_FILE, handler.importCatalog(file, MANAGER, PIN).status());
        assertThrows(NotApprovedException.class, () -> handler.importCatalog(file, MANAGER, "0000"));
    }

    // ---- the store database is down (AD-05) ----

    // the store database is the master: the operations answer "not available" and change nothing
    @Test
    void whenTheStoreDatabaseIsDownTheOperationsAnswerNotAvailable() throws Exception {
        Path file = Path.of(ManagerHandlerWithStoreTest.class.getResource("/catalog/catalog-export.json").toURI());
        down.set(true);

        assertEquals(Page.Status.NOT_AVAILABLE, handler.listHolds(MANAGER, PIN, 10, 0).status());
        assertEquals(Page.Status.NOT_AVAILABLE, handler.listSessionsToReview(MANAGER, PIN, 10, 0).status());
        assertEquals(StoreResult.NOT_AVAILABLE, handler.removeHold("KY-0001", MANAGER, PIN, "Down"));
        assertEquals(StoreResult.NOT_AVAILABLE, handler.changeDefaultTaxRate(new BigDecimal("0.085"), MANAGER, PIN));
        assertEquals(ReviewResult.STORE_NOT_AVAILABLE, handler.confirmSessionReview("R01-S0001", MANAGER, PIN, "Down"));
        assertEquals(CatalogImportResult.Status.STORE_NOT_AVAILABLE, handler.importCatalog(file, MANAGER, PIN).status());

        down.set(false);
        assertEquals(1, StoreTestDb.count("SELECT count(*) FROM item_hold WHERE serial_number = 'KY-0001'"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM settings WHERE setting_key = 'default_tax_rate' AND setting_value = '0.085'"));
    }
}
