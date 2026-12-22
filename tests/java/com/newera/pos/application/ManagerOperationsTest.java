package com.newera.pos.application;

import static com.newera.pos.application.Uc4Fakes.answers;
import static com.newera.pos.application.Uc4Fakes.fake;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.Uc4Fakes.FakeHR;
import com.newera.pos.application.Uc4Fakes.FakeSettings;
import com.newera.pos.application.Uc4Fakes.RecordingLog;
import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.Catalog;
import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.ConflictResolution;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.FlaggedProduct;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.RentalConflict;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.SessionToReview;
import com.newera.pos.application.interfaces.StockDifference;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.Rental;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of the store manager operations of ManagerHandler (system_interfaces.md §3.6, W14). The store database, the
 * queue, the employee list and the Catalog Source are fakes that answer what a test sets and remember the calls. The
 * manager is E-200 with PIN 9999 (FakeHR); E-100 is a cashier.
 */
class ManagerOperationsTest {

    static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");

    FakeHR hr;
    RecordingLog log;
    List<String> calls;                         // what the fakes were asked, in order
    Page<StockDifference> differences;
    Page<RentalConflict> conflicts;
    Page<ItemHold> holds;
    Page<ItemHold> secondPageOfHolds;
    Page<SessionToReview> sessions;
    StoreResult resolveAnswer;
    StoreResult settingAnswer;
    StoreResult writeAnswer;
    RentalResult openRental;
    Item localItem;
    CatalogImport importAnswer;
    List<FlaggedProduct> belowThreshold;
    FakeSettings settings;
    ManagerHandler handler;

    @BeforeEach
    void setUp() {
        hr = new FakeHR();
        log = new RecordingLog();
        calls = new ArrayList<>();
        differences = Page.of(List.of(), false);
        conflicts = Page.of(List.of(), false);
        holds = Page.of(List.of(), false);
        secondPageOfHolds = Page.of(List.of(), false);
        sessions = Page.of(List.of(), false);
        resolveAnswer = StoreResult.OK;
        settingAnswer = StoreResult.OK;
        writeAnswer = StoreResult.OK;
        openRental = RentalResult.notFound();
        localItem = null;
        importAnswer = CatalogImport.noNewFile();
        belowThreshold = List.of();
        settings = new FakeSettings();
        handler = handlerWith(holds);
    }

    /** The handler with the fakes of this test; {@code firstPageOfHolds} is what the store database lists first. */
    private ManagerHandler handlerWith(Page<ItemHold> firstPageOfHolds) {
        Map<String, Function<Object[], Object>> store = answers();
        store.put("listStockDifferences", a -> { calls.add("differences " + a[0] + "/" + a[1]); return differences; });
        store.put("listRentalConflicts", a -> { calls.add("conflicts " + a[0] + "/" + a[1]); return conflicts; });
        store.put("resolveRentalConflict", a -> { calls.add("resolve " + a[0] + "/" + a[1] + "/" + a[2]);
                return new ConflictResolution(resolveAnswer, null); });
        store.put("listHolds", a -> { calls.add("holds " + a[0] + "/" + a[1]); return (Integer) a[1] == 0 ? firstPageOfHolds : secondPageOfHolds; });
        store.put("changeSetting", a -> { calls.add("setting " + a[0] + "=" + a[1] + "/" + a[2]); return settingAnswer; });
        store.put("findOpenRentalOfItem", a -> openRental);
        store.put("removeHold", a -> { calls.add("removeHold " + a[0] + "/" + a[1]); return null; });
        store.put("listSessionsToReview", a -> { calls.add("sessions " + a[0] + "/" + a[1]); return sessions; });
        store.put("writeCatalog", a -> { calls.add("write " + ((Catalog) a[0]).products().size() + "/"
                + ((CatalogFileInfo) a[1]).name() + "/" + a[2]); return writeAnswer; });
        StoreDatabaseSync both = fake(StoreDatabaseSync.class, store);
        ItemRepository items = fake(ItemRepository.class, answers(
                "listBelowThreshold", a -> { calls.add("below " + a[0] + "/" + a[1]); return belowThreshold; },
                "findItem", a -> Optional.ofNullable(localItem)));
        EmployeeList employees = fake(EmployeeList.class, answers(
                "setLocallyDisabled", a -> { calls.add("disabled " + a[0] + "=" + a[1] + "/" + a[2]); return null; }));
        AccountingQueue queue = fake(AccountingQueue.class, answers(
                "resend", a -> { calls.add("resend " + a[0] + "/" + a[1] + "/" + a[2]); return null; },
                "status", a -> new QueueStatus(2, NOW, true, "field tax", "T-5")));
        CatalogSource source = fake(CatalogSource.class, answers(
                "importCatalog", a -> { calls.add("import " + a[0] + "/" + a[1]); return importAnswer; }));
        ManagerApproval approval = new ManagerApproval(hr, new Uc4Fakes.FakeEmployeeList(), new Store("NewEra"));
        return new ManagerHandler(approval, both, items, employees, queue, source, settings, null, null, log);   // card refunds: RentalConflictRefundTest
    }

    private static ItemHold hold(String serial) {
        return new ItemHold(serial, "R02", "T-" + serial, NOW);
    }

    // TC-UC4-170: the flagged products are the ones below the threshold and the products to check, with the same page (FR-68, FR-19)
    @Test
    void TC_UC4_170_flagged_products_have_both_lists() {
        belowThreshold = List.of(new FlaggedProduct("P-1", "Tent", 2, 5));
        differences = Page.of(List.of(new StockDifference(1, "P-2", "Stove", "R02", "T-9", 3, NOW)), true);

        FlaggedProducts result = handler.listFlaggedProducts("E-200", "9999", 20, 40);

        assertEquals(1, result.belowThreshold().size());
        assertEquals(3, result.stockDifferences().get(0).missingQuantity());
        assertTrue(result.stockCheckAvailable());
        assertTrue(result.hasMore());
        assertEquals(List.of("below 20/40", "differences 20/40"), calls);
    }

    // TC-UC4-171: with the store database down only the local list is returned, and it says so (FR-68)
    @Test
    void TC_UC4_171_flagged_products_without_the_store_database() {
        belowThreshold = List.of(new FlaggedProduct("P-1", "Tent", 2, 5));
        differences = Page.notAvailable();

        FlaggedProducts result = handler.listFlaggedProducts("E-200", "9999", 20, 0);

        assertEquals(1, result.belowThreshold().size());
        assertTrue(result.stockDifferences().isEmpty());
        assertFalse(result.stockCheckAvailable());
    }

    // TC-UC4-172: a cashier, a wrong PIN or an unknown ID are refused by every operation and nothing is read or written (BR-04, NFR-07)
    @Test
    void TC_UC4_172_every_operation_refuses_who_is_not_a_store_manager() {
        List<Runnable> operations = List.of(
                () -> handler.listFlaggedProducts("E-100", "1234", 20, 0),
                () -> handler.listRentalConflicts("E-100", "1234", 20, 0),
                () -> handler.resolveRentalConflict("C-1", "E-100", "1234", "reason"),
                () -> handler.resendAccountingRecord("T-1", "E-100", "1234", "reason"),
                () -> handler.listHolds("E-100", "1234", 20, 0),
                () -> handler.removeHold("SN-1", "E-100", "1234", "reason"),
                () -> handler.changeDefaultTaxRate(new BigDecimal("0.08"), "E-100", "1234"),
                () -> handler.disableEmployee("E-100", "E-100", "1234"),
                () -> handler.enableEmployee("E-100", "E-200", "0000"),
                () -> handler.listSessionsToReview("E-999", "9999", 20, 0),
                () -> handler.getAccountingQueueStatus("E-200", "0000"),
                () -> handler.importCatalog(Path.of("catalog.json"), "E-100", "1234"));

        for (Runnable operation : operations) {
            assertThrows(NotApprovedException.class, operation::run);
        }
        assertTrue(calls.isEmpty());
    }

    // TC-UC4-173: the operations that need a reason refuse an empty one before the store manager is even checked (400)
    @Test
    void TC_UC4_173_reason_is_required() {
        assertThrows(IllegalArgumentException.class, () -> handler.resolveRentalConflict("C-1", "E-200", "9999", " "));
        assertThrows(IllegalArgumentException.class, () -> handler.resendAccountingRecord("T-1", "E-200", "9999", null));
        assertThrows(IllegalArgumentException.class, () -> handler.removeHold("SN-1", "E-200", "9999", ""));
        assertEquals(0, hr.checks);
        assertTrue(calls.isEmpty());
    }

    // TC-UC4-174: the lists of the store database pass their page and the answer; NOT_AVAILABLE is passed on (AD-05)
    @Test
    void TC_UC4_174_lists_of_the_store_database() {
        conflicts = Page.of(List.of(new RentalConflict("C-1", "SN-1", "T-1", "T-2", NOW)), false);
        sessions = Page.of(List.of(new SessionToReview("S-1", "R02", "E-100", NOW, NOW, Money.ofCents(-700), false)), true);
        holds = Page.notAvailable();
        handler = handlerWith(holds);

        assertEquals("C-1", handler.listRentalConflicts("E-200", "9999", 10, 0).items().get(0).conflictID());
        Page<SessionToReview> toReview = handler.listSessionsToReview("E-200", "9999", 5, 5);
        assertTrue(toReview.hasMore());
        assertEquals(Page.Status.NOT_AVAILABLE, handler.listHolds("E-200", "9999", 20, 0).status());
        assertEquals(List.of("conflicts 10/0", "sessions 5/5", "holds 20/0"), calls);
    }

    // TC-UC4-175: a conflict is resolved in the name of the approved store manager and the store answer is passed on (AD-05, QA-16)
    @Test
    void TC_UC4_175_resolve_rental_conflict() {
        assertEquals(StoreResult.OK, handler.resolveRentalConflict("C-1", "E-200", "9999", "customer called"));
        resolveAnswer = StoreResult.NOT_TO_REVIEW;
        assertEquals(StoreResult.NOT_TO_REVIEW, handler.resolveRentalConflict("C-9", "E-200", "9999", "x"));
        assertEquals(List.of("resolve C-1/E-200/customer called", "resolve C-9/E-200/x"), calls);
    }

    // TC-UC4-176: the corrected first record is sent again in the name of the store manager, with the reason (AD-06)
    @Test
    void TC_UC4_176_resend_accounting_record() {
        handler.resendAccountingRecord("T-5", "E-200", "9999", "tax field corrected");

        assertEquals(List.of("resend T-5/E-200/tax field corrected"), calls);
    }

    // TC-UC4-177: a hold is removed with its own transaction, who did it and why go to the log, and the PIN never does (AD-05, NFR-08)
    @Test
    void TC_UC4_177_remove_hold() {
        handler = handlerWith(Page.of(List.of(hold("SN-1")), false));

        assertEquals(StoreResult.OK, handler.removeHold("SN-1", "E-200", "9999", "register crashed"));

        assertEquals(List.of("holds 100/0", "removeHold SN-1/T-SN-1"), calls);
        assertEquals(1, log.warnings.size());
        assertTrue(log.warnings.get(0).contains("SN-1") && log.warnings.get(0).contains("E-200")
                && log.warnings.get(0).contains("register crashed"));
        assertFalse(log.warnings.get(0).contains("9999"));
    }

    // TC-UC4-178: the hold is found also when it is not on the first page of the store database
    @Test
    void TC_UC4_178_remove_hold_on_a_later_page() {
        handler = handlerWith(Page.of(List.of(hold("SN-1")), true));
        secondPageOfHolds = Page.of(List.of(hold("SN-2")), false);

        assertEquals(StoreResult.OK, handler.removeHold("SN-2", "E-200", "9999", "old"));

        assertEquals(List.of("holds 100/0", "holds 100/100", "removeHold SN-2/T-SN-2"), calls);
    }

    // TC-UC4-163: the rental of this register is not seen by findOpenRentalOfItem (other registers only): the local item says RENTED
    @Test
    void TC_UC4_163_hold_of_an_item_rented_at_this_register_is_kept() {
        handler = handlerWith(Page.of(List.of(hold("SN-1")), false));
        localItem = new Item("SN-1", ItemStatus.RENTED, null);
        openRental = RentalResult.notFound();

        assertThrows(IllegalStateException.class, () -> handler.removeHold("SN-1", "E-200", "9999", "x"));

        localItem = new Item("SN-1", ItemStatus.AVAILABLE, null);
        assertEquals(StoreResult.OK, handler.removeHold("SN-1", "E-200", "9999", "x"));
    }

    // TC-UC4-179: an item that is rented now keeps its hold (409); an item without hold or a store that is down change nothing
    @Test
    void TC_UC4_179_hold_that_cannot_be_removed() {
        handler = handlerWith(Page.of(List.of(hold("SN-1")), false));
        openRental = RentalResult.found(new Rental("RENT-1", NOW));
        assertThrows(IllegalStateException.class, () -> handler.removeHold("SN-1", "E-200", "9999", "x"));

        openRental = RentalResult.notFound();
        assertEquals(StoreResult.NOT_TO_REVIEW, handler.removeHold("SN-7", "E-200", "9999", "x"));

        handler = handlerWith(Page.notAvailable());
        assertEquals(StoreResult.NOT_AVAILABLE, handler.removeHold("SN-1", "E-200", "9999", "x"));

        assertTrue(calls.stream().noneMatch(c -> c.startsWith("removeHold")));
        assertTrue(log.warnings.isEmpty());
    }

    // TC-UC4-180: the default tax rate is written to the store database as a fraction, in the name of the store manager (FR-69)
    @Test
    void TC_UC4_180_change_default_tax_rate() {
        assertEquals(StoreResult.OK, handler.changeDefaultTaxRate(new BigDecimal("0.0825"), "E-200", "9999"));
        assertEquals(StoreResult.OK, handler.changeDefaultTaxRate(new BigDecimal("0.100"), "E-200", "9999"));
        settingAnswer = StoreResult.NOT_AVAILABLE;
        assertEquals(StoreResult.NOT_AVAILABLE, handler.changeDefaultTaxRate(BigDecimal.ZERO, "E-200", "9999"));

        assertEquals(List.of("setting default_tax_rate=0.0825/E-200", "setting default_tax_rate=0.1/E-200",
                "setting default_tax_rate=0/E-200"), calls);
    }

    // TC-UC4-181: a rate below 0 or above 1 (8.25 instead of 0.0825) is refused before anything is checked or written (FR-69)
    @Test
    void TC_UC4_181_tax_rate_out_of_range_is_refused() {
        assertThrows(IllegalArgumentException.class, () -> handler.changeDefaultTaxRate(new BigDecimal("8.25"), "E-200", "9999"));
        assertThrows(IllegalArgumentException.class, () -> handler.changeDefaultTaxRate(new BigDecimal("-0.01"), "E-200", "9999"));
        assertThrows(IllegalArgumentException.class, () -> handler.changeDefaultTaxRate(null, "E-200", "9999"));
        assertEquals(0, hr.checks);
        assertTrue(calls.isEmpty());
    }

    // TC-UC4-182: an employee is disabled and enabled in the local list in the name of the store manager (FR-70)
    @Test
    void TC_UC4_182_disable_and_enable_employee() {
        handler.disableEmployee("E-100", "E-200", "9999");
        handler.enableEmployee("E-100", "E-200", "9999");

        assertEquals(List.of("disabled E-100=true/E-200", "disabled E-100=false/E-200"), calls);
    }

    // TC-UC4-183: the status of the Accounting queue is the one of the queue, with the refused first record (FR-76)
    @Test
    void TC_UC4_183_accounting_queue_status() {
        QueueStatus status = handler.getAccountingQueueStatus("E-200", "9999");

        assertEquals(2, status.waiting());
        assertTrue(status.firstRejected());
        assertEquals("T-5", status.firstTransactionID());
    }

    // TC-UC4-184: a valid file is written to the store database with the number of its products (IR-17)
    @Test
    void TC_UC4_184_import_valid_catalog() {
        ProductDescription tent = new ProductDescription("P-1", "Tent", Money.ofCents(9_900), 5, 2, false, null, null);
        ProductDescription stove = new ProductDescription("P-2", "Stove", Money.ofCents(3_450), 8, 3, false, null, null);
        importAnswer = CatalogImport.valid(new Catalog(List.of(tent, stove), List.of()),
                new CatalogFileInfo("catalog.json", NOW));

        CatalogImportResult result = handler.importCatalog(Path.of("catalog.json"), "E-200", "9999");

        assertEquals(CatalogImportResult.Status.IMPORTED, result.status());
        assertEquals(2, result.products());
        assertEquals(List.of("import catalog.json/null", "write 2/catalog.json/E-200"), calls);
    }

    // TC-UC4-185: a file with errors, a file that cannot be read, no new file and a store that is down: nothing is written (IR-17)
    @Test
    void TC_UC4_185_import_that_writes_nothing() {
        importAnswer = CatalogImport.rejected("missing field price");
        CatalogImportResult rejected = handler.importCatalog(Path.of("c.json"), "E-200", "9999");
        assertEquals(CatalogImportResult.Status.REJECTED, rejected.status());
        assertEquals("missing field price", rejected.reason());

        importAnswer = CatalogImport.notAvailable("share not reachable");
        assertEquals(CatalogImportResult.Status.FILE_NOT_AVAILABLE, handler.importCatalog(Path.of("c.json"), "E-200", "9999").status());

        importAnswer = CatalogImport.noNewFile();
        assertEquals(CatalogImportResult.Status.NO_NEW_FILE, handler.importCatalog(Path.of("c.json"), "E-200", "9999").status());

        importAnswer = CatalogImport.valid(new Catalog(), new CatalogFileInfo("c.json", NOW));
        writeAnswer = StoreResult.NOT_AVAILABLE;
        assertEquals(CatalogImportResult.Status.STORE_NOT_AVAILABLE, handler.importCatalog(Path.of("c.json"), "E-200", "9999").status());

        assertTrue(calls.stream().filter(c -> c.startsWith("write")).count() == 1);   // only the last one tried to write
    }

    // TC-UC4-186: a page that is not valid (limit 0, limit over 100, negative offset) is refused before the manager is checked
    @Test
    void TC_UC4_186_wrong_page_is_refused() {
        assertThrows(IllegalArgumentException.class, () -> handler.listHolds("E-200", "9999", 0, 0));
        assertThrows(IllegalArgumentException.class, () -> handler.listRentalConflicts("E-200", "9999", 101, 0));
        assertThrows(IllegalArgumentException.class, () -> handler.listSessionsToReview("E-200", "9999", 20, -1));
        assertThrows(IllegalArgumentException.class, () -> handler.listFlaggedProducts("E-200", "9999", 20, -1));
        assertEquals(0, hr.checks);
    }
}
