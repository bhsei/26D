package com.newera.pos.technical.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.ConfirmResult;
import com.newera.pos.application.FindRentalResult;
import com.newera.pos.application.LineResult;
import com.newera.pos.application.PaymentOutcome;
import com.newera.pos.application.RegisterFixture;
import com.newera.pos.application.RentalHandler;
import com.newera.pos.application.RentalLineResult;
import com.newera.pos.application.RentalReturnHandler;
import com.newera.pos.application.ReturnHandler;
import com.newera.pos.application.SaleHandler;
import com.newera.pos.application.TotalResult;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.RentalTotals;
import com.newera.pos.technical.external.stub.CatalogSourceStub;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Integration tests from the handlers to the store database: the real handlers and the SQLite repositories of register R01
 * work as in the shop, then the real {@link JdbcStoreDatabaseSync} sends what is waiting to a real PostgreSQL (skipped when
 * there is none, see {@link StoreTestDb}). The store database holds the test data of R01 already; register R02 has no handler,
 * it only holds an item through its own sync object.
 */
class RegisterToStoreFlowTest {

    private SqliteDatabase local;
    private JdbcStoreDatabaseSync sync;
    private JdbcStoreDatabaseSync syncOfR02;
    private SqliteDatabase localOfR02;
    private RegisterFixture register;

    @BeforeEach
    void setUp() {
        StoreTestDb.reset();
        JdbcStoreDatabaseSync.ConnectionSource connections = StoreTestDb.registerConnections();
        local = LocalTestDb.withTestData();
        sync = new JdbcStoreDatabaseSync(connections, local, "R01");
        localOfR02 = SqliteDatabase.inMemory();
        localOfR02.createSchema();
        localOfR02.ensureRegister("R02");
        syncOfR02 = new JdbcStoreDatabaseSync(connections, localOfR02, "R02");
        register = new RegisterFixture(local, sync);
    }

    @AfterEach
    void tearDown() {
        if (local != null) {
            local.close();
            localOfR02.close();
        }
    }

    // UC1 and UC2 at the register, then the store database: it changes its stock by the quantities sold and returned
    @Test
    void aSaleAndAReturnChangeTheStockOfTheStoreDatabaseByQuantities() {
        int before = StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1002'");
        SaleHandler sale = register.saleHandler();
        sale.makeNewSale();
        assertEquals(LineResult.Status.ADDED, sale.enterItem("P-1002", 3).status());
        TotalResult totals = sale.endSale();
        PaymentOutcome paid = sale.makePayment(totals.total().plus(Money.ofCents(1000)), TenderType.CASH);
        ReturnHandler back = register.returnHandler();
        back.makeNewReturn();
        back.findSale(paid.receiptNumber());
        back.enterReturnItem("P-1002", 1, ItemCondition.RESELLABLE);
        ConfirmResult returned = back.confirmReturn();
        assertEquals(ConfirmResult.Status.SAVED, returned.status());

        assertTrue(sync.sendWaitingRecordsUp().isOk());
        assertEquals(before - 3 + 1, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1002'"));
        assertEquals(totals.total().cents(), StoreTestDb.count("SELECT total_cents FROM pos_transaction WHERE transaction_id = ?",
                paid.receiptNumber()));
        assertEquals(paid.receiptNumber(), StoreTestDb.text("SELECT original_transaction_id FROM pos_transaction WHERE transaction_id = ?",
                returned.receiptNumber()));
        assertEquals(1, StoreTestDb.count("SELECT sum(quantity) FROM return_line WHERE transaction_id = ?", returned.receiptNumber()));
    }

    /** UC3 for the kayak KY-0002 (1 day, cash); answers the rental number. */
    private String rentKayak() {
        RentalHandler rental = register.rentalHandler();
        String id = rental.makeNewRental();
        assertEquals(CustomerResult.Status.FOUND, rental.enterCustomerID("R01-C000001").status());
        RentalLineResult added = rental.enterRentalItem("KY-0002");
        assertEquals(RentalLineResult.Status.ADDED, added.status());
        rental.selectRentalPeriod(added.lineNumber(), 1);
        RentalTotals totals = rental.endRental();
        assertEquals(PaymentOutcome.Status.APPROVED,
                rental.makePayment(totals.total().plus(Money.ofCents(1000)), TenderType.CASH).status());
        return id;
    }

    // TC-UC5-32: UC3 and UC5: the kayak is held in the store database during the rental, and free again when the return is sent
    @Test
    void aRentalHoldsTheKayakAndItsReturnFreesIt() {
        String rentalID = rentKayak();
        assertEquals("R01", StoreTestDb.text("SELECT register_id FROM item_hold WHERE serial_number = 'KY-0002'"));
        assertTrue(sync.sendWaitingRecordsUp().isOk());
        assertEquals("RENTED", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));

        RentalReturnHandler back = register.rentalReturnHandler();
        back.makeNewRentalReturn();
        assertEquals(FindRentalResult.Status.FOUND, back.findRental("KY-0002").status());
        back.recordCondition(ItemCondition.UNDAMAGED, null);
        assertEquals(ConfirmResult.Status.SAVED, back.confirmRentalReturn().status());
        assertTrue(sync.sendWaitingRecordsUp().isOk());
        assertEquals("AVAILABLE", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertEquals(0, StoreTestDb.count("SELECT count(*) FROM item_hold WHERE serial_number = 'KY-0002'"));
        assertEquals(rentalID, StoreTestDb.text("SELECT rental_transaction_id FROM rental_return_line WHERE rental_transaction_id = ?", rentalID));
    }

    // UC3 at two registers: R02 holds the kayak first, so the cashier of R01 cannot rent it (the hold is in the store database)
    @Test
    void aKayakHeldByAnotherRegisterCannotBeRented() {
        assertEquals(HoldResult.HELD, syncOfR02.putHold("KY-0002", "R02-000001"));
        RentalHandler rental = register.rentalHandler();
        rental.makeNewRental();
        assertEquals(RentalLineResult.Status.ITEM_NOT_AVAILABLE, rental.enterRentalItem("KY-0002").status());
        assertEquals("R02", StoreTestDb.text("SELECT register_id FROM item_hold WHERE serial_number = 'KY-0002'"));
    }

    // IR-17: the export file of the back office goes through the Catalog Source stub into the store database and then to the
    // registers: stock and the RENTED status are not changed by the file, and the same file is not imported twice
    @Test
    void theCatalogFileReachesTheStoreDatabaseAndIsNotImportedTwice() throws Exception {
        Path file = Path.of(RegisterToStoreFlowTest.class.getResource("/catalog/catalog-export.json").toURI());
        CatalogSourceStub source = new CatalogSourceStub();
        SqliteSettingsRepository settings = new SqliteSettingsRepository(local);
        CatalogImport imported = source.importCatalog(file, settings.current().lastCatalogFile());
        assertEquals(CatalogImport.Status.VALID, imported.status());

        assertEquals(StoreResult.OK, sync.writeCatalog(imported.catalog(), imported.file(), null));
        assertEquals(4, StoreTestDb.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));           // the file has no stock
        assertEquals("RENTED", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));      // the file says AVAILABLE
        assertEquals("UNDER_MAINTENANCE", StoreTestDb.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));

        assertTrue(sync.copyMasterDataDown().isOk());
        assertEquals(imported.file(), settings.current().lastCatalogFile());
        assertEquals(CatalogImport.Status.NO_NEW_FILE, source.importCatalog(file, settings.current().lastCatalogFile()).status());
    }
}
