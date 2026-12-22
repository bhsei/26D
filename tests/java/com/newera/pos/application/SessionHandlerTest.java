package com.newera.pos.application;

import static com.newera.pos.application.Uc4Fakes.answers;
import static com.newera.pos.application.Uc4Fakes.entry;
import static com.newera.pos.application.Uc4Fakes.fake;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.Uc4Fakes.CountingSyncJob;
import com.newera.pos.application.Uc4Fakes.FakeCatalog;
import com.newera.pos.application.Uc4Fakes.FakeDrawer;
import com.newera.pos.application.Uc4Fakes.FakeEmployeeList;
import com.newera.pos.application.Uc4Fakes.FakeHR;
import com.newera.pos.application.Uc4Fakes.FakeSessionRepository;
import com.newera.pos.application.Uc4Fakes.FakeSettings;
import com.newera.pos.application.Uc4Fakes.RecordingLog;
import com.newera.pos.application.interfaces.Catalog;
import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.EmployeeListResult;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.LocalHold;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Register;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.Transaction;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.RentalReturn;
import com.newera.pos.domain.transactions.Return;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.technical.logging.MemorySystemStatusBoard;
import java.util.NoSuchElementException;

/**
 * Unit tests of SessionHandler (UC4: contracts 16 to 21). Every external system and every repository is a fake
 * (DC-01). The background executor runs the jobs at once ({@code Runnable::run}), so a test can check their result
 * right after {@code startUp()}.
 */
class SessionHandlerTest {

    static final Instant NOW = Instant.parse("2026-12-08T09:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final String PIN = "1234";

    // the fakes of one test (a new set for every test: no test depends on another)
    FakeHR hr;
    FakeEmployeeList employees;
    FakeSessionRepository sessions;
    FakeSettings settings;
    FakeDrawer drawer;
    RecordingLog log;
    CountingSyncJob syncJob;
    FakeCatalog catalog;
    Register register;
    Store store;

    // what the fakes of the large interfaces recorded
    List<String> deletedAuthorizations;
    List<String> voidedAuthorizations;
    List<String> removedLocalHolds;
    List<String> removedStoreHolds;
    List<String> syncCalls;
    List<String> written;                       // catalog writes: "<file name>/<managerID>"
    List<LocalHold> localHolds;
    List<String> authorizationsOnDisk;
    PaymentResult.Status voidAnswer;
    Optional<Rental> openRentalOfItem;
    CatalogImport importAnswer;
    StoreResult writeAnswer;
    MemorySystemStatusBoard board;
    QueueStatus queueStatus;
    List<Transaction> savedTransactions;
    List<PendingRefund> pendingRefunds;
    List<PendingRefund> refusedRefunds;
    List<String> printed;                       // receipt numbers sent to the printer
    PrinterStatus printerAnswer;
    Receipt lastReceipt;

    @BeforeEach
    void setUp() {
        hr = new FakeHR();
        employees = new FakeEmployeeList();
        sessions = new FakeSessionRepository();
        settings = new FakeSettings();
        drawer = new FakeDrawer();
        log = new RecordingLog();
        syncJob = new CountingSyncJob();
        catalog = new FakeCatalog();
        register = new Register("R-01", CLOCK);
        store = new Store("NewEra");
        deletedAuthorizations = new ArrayList<>();
        voidedAuthorizations = new ArrayList<>();
        removedLocalHolds = new ArrayList<>();
        removedStoreHolds = new ArrayList<>();
        syncCalls = new ArrayList<>();
        written = new ArrayList<>();
        localHolds = new ArrayList<>();
        authorizationsOnDisk = new ArrayList<>();
        voidAnswer = PaymentResult.Status.APPROVED;
        openRentalOfItem = Optional.empty();
        importAnswer = CatalogImport.noNewFile();
        writeAnswer = StoreResult.OK;
        board = new MemorySystemStatusBoard();
        queueStatus = new QueueStatus(0, null, false, null, null);
        savedTransactions = new ArrayList<>();
        pendingRefunds = new ArrayList<>();
        refusedRefunds = new ArrayList<>();
        printed = new ArrayList<>();
        printerAnswer = PrinterStatus.READY;
        lastReceipt = null;
    }

    AccountingQueue queue() {
        return fake(AccountingQueue.class, answers("status", a -> queueStatus));
    }

    ReceiptPrinter printer() {
        return fake(ReceiptPrinter.class, answers("print", a -> { printed.add(((Receipt) a[0]).getNumber()); return printerAnswer; }));
    }

    /** Builds the handler with the fakes of this test. */
    SessionHandler handler() {
        TransactionRepository transactions = fake(TransactionRepository.class, answers(
                "findOpenAuthorizations", a -> new ArrayList<>(authorizationsOnDisk),
                "deleteOpenAuthorization", a -> { deletedAuthorizations.add((String) a[0]); return null; },
                "findOpenRentalOfItem", a -> openRentalOfItem,
                "findReceipt", a -> savedTransactions.stream().filter(t -> t.transactionID().equals(a[0])).findFirst().map(Transaction::getReceipt),
                "lastReceipt", a -> Optional.ofNullable(lastReceipt),
                "findRefundsInState", a -> a[0] == RefundState.PENDING ? pendingRefunds : refusedRefunds));
        ItemRepository items = fake(ItemRepository.class, answers(
                "localHolds", a -> localHolds,
                "removeLocalHold", a -> { removedLocalHolds.add((String) a[0]); return null; }));
        StoreDatabaseSync sync = fake(StoreDatabaseSync.class, answers(
                "copyMasterDataDown", a -> { syncCalls.add("down"); return null; },
                "sendWaitingRecordsUp", a -> { syncCalls.add("up"); return null; },
                "removeHold", a -> { removedStoreHolds.add(a[0] + "/" + a[1]); return null; },
                "writeCatalog", a -> { written.add(((CatalogFileInfo) a[1]).name() + "/" + a[2]); return writeAnswer; }));
        PaymentService payment = fake(PaymentService.class, answers(
                "voidAuthorization", a -> {
                    voidedAuthorizations.add((String) a[0]);
                    return voidAnswer == PaymentResult.Status.NOT_AVAILABLE
                            ? PaymentResult.notAvailable("timeout") : PaymentResult.approved("A1", "REF", "1111");
                }));
        CatalogSource source = fake(CatalogSource.class, answers("importCatalog", a -> importAnswer));
        return new SessionHandler(register, store, catalog, hr, employees, sessions, transactions, items, settings,
                sync, payment, source, drawer, syncJob, log, CLOCK, Runnable::run,
                queue(), board, printer());
    }

    /** Log in as the test cashier and open the session with 100.00. */
    SessionHandler handlerWithOpenSession() {
        SessionHandler handler = handler();
        handler.logIn("E-100", PIN);
        handler.enterOpeningCash(Money.ofCents(10_000));
        return handler;
    }

    // =============================== Contract 16: startUp ===============================

    // TC-UC4-01: start-up with data available answers OK with the register ID and starts the background jobs (FR-41, FR-42)
    @Test
    void TC_UC4_01_start_up_ok_returns_register_id_and_starts_jobs() {
        StartUpResult result = handler().startUp();

        assertEquals(StartUpResult.Status.OK, result.status());
        assertEquals("R-01", result.registerID());
        assertEquals(1, syncJob.starts);
        assertTrue(syncCalls.isEmpty());                      // the periodic jobs are scheduled, not run, by startUp
        assertNull(register.currentSession());                // start-up never creates a session
        assertTrue(sessions.opened.isEmpty());
    }

    // TC-UC4-02: the product catalog is not available: error, no login, nothing changes (2a, FR-41)
    @Test
    void TC_UC4_02_catalog_not_available_gives_error() {
        catalog.available = false;

        StartUpResult result = handler().startUp();

        assertEquals(StartUpResult.Status.ERROR, result.status());
        assertNull(result.registerID());
        assertEquals(0, syncJob.starts);
        assertTrue(syncCalls.isEmpty());
    }

    // TC-UC4-03: the stored data cannot be read: error, no login (2a, FR-41); the warning has no personal data
    @Test
    void TC_UC4_03_unreadable_stored_data_gives_error() {
        sessions.unreadable = true;

        StartUpResult result = handler().startUp();

        assertEquals(StartUpResult.Status.ERROR, result.status());
        assertEquals(0, syncJob.starts);
        assertEquals(1, log.warnings.size());
    }

    // TC-UC4-04: a session left open by a failure is ended as interrupted at the restart, without closing cash (*a, FR-63, FR-48)
    @Test
    void TC_UC4_04_open_session_after_failure_is_interrupted() {
        CashierSession old = new CashierSession("R-01-OLD", store.addEmployee(
                new com.newera.pos.domain.store.Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true)),
                Instant.parse("2026-12-07T09:00:00Z"), Money.ofCents(5_000));
        sessions.openAfterFailure = old;

        StartUpResult result = handler().startUp();

        assertEquals(StartUpResult.Status.OK, result.status());
        assertTrue(old.isInterrupted());
        assertEquals(NOW, old.getEndTime());
        assertNull(old.getClosingCash());
        assertEquals(List.of(old), sessions.closed);           // saved locally, to be sent to the store database later
    }

    // TC-UC4-05: no open session after a failure: no session is closed
    @Test
    void TC_UC4_05_no_old_session_closes_nothing() {
        handler().startUp();

        assertTrue(sessions.closed.isEmpty());
    }

    // TC-UC4-06: an open card authorization is voided and removed; one that cannot be voided stays for the next start-up (IR-15)
    @Test
    void TC_UC4_06_open_authorizations_are_voided_and_removed() {
        authorizationsOnDisk.add("T-1");

        handler().startUp();

        assertEquals(List.of("T-1"), voidedAuthorizations);
        assertEquals(List.of("T-1"), deletedAuthorizations);
    }

    // TC-UC4-07: when the Payment Service is not available the authorization is not removed (IR-15, AD-07)
    @Test
    void TC_UC4_07_authorization_stays_when_void_not_available() {
        authorizationsOnDisk.add("T-1");
        authorizationsOnDisk.add("T-2");
        voidAnswer = PaymentResult.Status.NOT_AVAILABLE;

        handler().startUp();

        assertEquals(List.of("T-1", "T-2"), voidedAuthorizations);   // both are tried
        assertTrue(deletedAuthorizations.isEmpty());
    }

    // TC-UC4-08: the local employee list is replaced after a successful connection to the HR System (FR-46, IR-09)
    @Test
    void TC_UC4_08_employee_list_is_refreshed() {
        handler().startUp();

        assertNotNull(employees.replacedWith);
        assertEquals(3, employees.replacedWith.size());
    }

    // TC-UC4-09: when the HR System is not available the local list is kept as it is (IR-09)
    @Test
    void TC_UC4_09_employee_list_kept_when_hr_not_available() {
        hr.available = false;

        handler().startUp();

        assertNull(employees.replacedWith);
    }

    // TC-UC4-10: a valid new catalog file is written to the store database, without a store manager (IR-17)
    @Test
    void TC_UC4_10_valid_catalog_is_written_to_store_database() {
        importAnswer = CatalogImport.valid(new Catalog(), new CatalogFileInfo("catalog-1208.csv", NOW));

        handler().startUp();

        assertEquals(List.of("catalog-1208.csv/null"), written);
        assertTrue(log.warnings.isEmpty());
    }

    // TC-UC4-11: a valid catalog while the store database is down: warning, the previous catalog is kept (IR-17, AD-05)
    @Test
    void TC_UC4_11_catalog_not_written_when_store_database_down() {
        importAnswer = CatalogImport.valid(new Catalog(), new CatalogFileInfo("catalog-1208.csv", NOW));
        writeAnswer = StoreResult.NOT_AVAILABLE;

        handler().startUp();

        assertEquals(1, log.warnings.size());
        assertTrue(log.warnings.get(0).startsWith("catalog not written"));
    }

    // TC-UC4-12: a rejected file or an unreachable file location: warning with the reason, nothing is written (IR-17)
    @Test
    void TC_UC4_12_rejected_or_unreachable_catalog_is_only_logged() {
        importAnswer = CatalogImport.rejected("row 7: price missing");
        handler().startUp();
        importAnswer = CatalogImport.notAvailable("timeout");
        handler().startUp();

        assertTrue(written.isEmpty());
        assertEquals(List.of("catalog export not imported | row 7: price missing",
                "catalog export not imported | timeout"), log.warnings);
    }

    // TC-UC4-13: no new file: nothing is written and nothing is logged (IR-17)
    @Test
    void TC_UC4_13_no_new_catalog_file_does_nothing() {
        handler().startUp();

        assertTrue(written.isEmpty());
        assertTrue(log.warnings.isEmpty());
    }

    // TC-UC4-14: the import uses the file and the last imported file of the settings (IR-17)
    @Test
    void TC_UC4_14_import_uses_the_settings() {
        CatalogFileInfo last = new CatalogFileInfo("catalog-1207.csv", NOW.minus(Duration.ofDays(1)));
        settings.settings = new Settings(BigDecimal.ZERO, Path.of("/data/catalog.csv"), last, Duration.ofHours(24));
        List<Object> seen = new ArrayList<>();
        CatalogSource source = fake(CatalogSource.class, answers("importCatalog", a -> {
            seen.add(a[0]);
            seen.add(a[1]);
            return CatalogImport.noNewFile();
        }));
        SessionHandler handler = new SessionHandler(register, store, catalog, hr, employees, sessions,
                fake(TransactionRepository.class, answers("findOpenAuthorizations", a -> List.of())),
                fake(ItemRepository.class, answers("localHolds", a -> List.of())),
                settings,
                fake(StoreDatabaseSync.class, answers("copyMasterDataDown", a -> null, "sendWaitingRecordsUp", a -> null)),
                fake(PaymentService.class, answers()), source, drawer, syncJob, log, CLOCK, Runnable::run, queue(), board, printer());

        handler.startUp();

        assertEquals(List.of(Path.of("/data/catalog.csv"), last), seen);
    }

    // TC-UC4-15: a hold of a rental that is not open any more is released locally and in the store database (Contract 16, F-8)
    @Test
    void TC_UC4_15_hold_of_a_rental_that_is_not_open_is_released() {
        localHolds.add(new LocalHold("SN-1", "T-9", NOW.minus(Duration.ofHours(2))));
        openRentalOfItem = Optional.empty();                  // the rental was never saved: the crash came first

        handler().startUp();

        assertEquals(List.of("SN-1"), removedLocalHolds);
        assertEquals(List.of("SN-1/T-9"), removedStoreHolds);
    }

    // TC-UC4-16: a hold of a rental that is still open stays (Contract 16)
    @Test
    void TC_UC4_16_hold_of_an_open_rental_stays() {
        localHolds.add(new LocalHold("SN-1", "T-9", NOW.minus(Duration.ofHours(2))));
        openRentalOfItem = Optional.of(new Rental("T-9", LocalDate.of(2026, 12, 7)));

        handler().startUp();

        assertTrue(removedLocalHolds.isEmpty());
        assertTrue(removedStoreHolds.isEmpty());
    }

    // TC-UC4-17: an open rental of the item with ANOTHER transaction ID does not keep the hold (Contract 16)
    @Test
    void TC_UC4_17_hold_of_another_rental_is_released() {
        localHolds.add(new LocalHold("SN-1", "T-9", NOW));
        openRentalOfItem = Optional.of(new Rental("T-5", LocalDate.of(2026, 12, 7)));

        handler().startUp();

        assertEquals(List.of("SN-1"), removedLocalHolds);
    }

    // TC-UC4-18: a background job that fails does not stop the start-up and is logged without data (NFR-02, NFR-08)
    @Test
    void TC_UC4_18_failing_background_job_is_logged_and_start_up_continues() {
        authorizationsOnDisk.add("T-1");
        PaymentService broken = fake(PaymentService.class, answers("voidAuthorization", a -> {
            throw new IllegalStateException("card 4111111111111111 failed");
        }));
        SessionHandler handler = new SessionHandler(register, store, catalog, hr, employees, sessions,
                fake(TransactionRepository.class, answers("findOpenAuthorizations", a -> List.of("T-1"))),
                fake(ItemRepository.class, answers("localHolds", a -> List.of())),
                settings,
                fake(StoreDatabaseSync.class, answers("copyMasterDataDown", a -> null, "sendWaitingRecordsUp", a -> null)),
                broken, fake(CatalogSource.class, answers("importCatalog", a -> CatalogImport.noNewFile())),
                drawer, syncJob, log, CLOCK, Runnable::run, queue(), board, printer());

        StartUpResult result = handler.startUp();

        assertEquals(StartUpResult.Status.OK, result.status());
        assertEquals(1, log.warnings.size());
        assertTrue(log.warnings.get(0).contains("voiding of open authorizations"));
        assertFalse(log.warnings.get(0).contains("4111"));    // only the type of the error is logged
        assertNotNull(employees.replacedWith);                // the next job still ran
    }

    // =============================== Contract 17: logIn ===============================

    // TC-UC4-20: a valid cashier is accepted; the cashier waits for the opening cash, no session exists yet (FR-40, FR-43, FR-44)
    @Test
    void TC_UC4_20_valid_cashier_is_accepted() {
        LoginResult result = handler().logIn("E-100", PIN);

        assertEquals(LoginResult.Status.OK, result.status());
        assertEquals("Test Cashier", result.cashierName());
        assertFalse(result.localListUsed());
        assertNull(result.lastUpdate());
        assertNull(register.currentSession());
        assertTrue(sessions.opened.isEmpty());
    }

    // TC-UC4-21: unknown employee, inactive employee and wrong PIN are all refused with the same reason (6a, 6b)
    @Test
    void TC_UC4_21_unknown_inactive_or_wrong_pin_is_refused() {
        SessionHandler handler = handler();

        LoginResult unknown = handler.logIn("E-999", PIN);
        LoginResult inactive = handler.logIn("E-300", "1111");
        LoginResult wrongPin = handler.logIn("E-100", "0000");

        for (LoginResult result : List.of(unknown, inactive, wrongPin)) {
            assertEquals(LoginResult.Status.REFUSED, result.status());
            assertEquals(LoginResult.Reason.REJECTED, result.reason());
            assertNull(result.cashierName());
        }
        // and none of them can open a session
        assertEquals(OpeningResult.Status.NOT_LOGGED_IN, handler.enterOpeningCash(Money.ZERO).status());
    }

    // TC-UC4-22: a store manager is not a cashier: refused as in 6a
    @Test
    void TC_UC4_22_store_manager_cannot_log_in_as_cashier() {
        LoginResult result = handler().logIn("E-200", "9999");

        assertEquals(LoginResult.Status.REFUSED, result.status());
        assertEquals(LoginResult.Reason.REJECTED, result.reason());
    }

    // TC-UC4-23: HR System not available: the local list is used and the warning has the date of its last update (6c, FR-45)
    @Test
    void TC_UC4_23_local_list_is_used_when_hr_not_available() {
        hr.available = false;
        Instant lastUpdate = NOW.minus(Duration.ofHours(3));
        employees.lastUpdate = lastUpdate;
        employees.entries.put("E-100", entry("E-100", "Test Cashier", EmployeeRole.CASHIER, true, PIN));

        LoginResult result = handler().logIn("E-100", PIN);

        assertEquals(LoginResult.Status.OK, result.status());
        assertTrue(result.localListUsed());
        assertEquals(lastUpdate, result.lastUpdate());
        assertEquals("Test Cashier", result.cashierName());
    }

    // TC-UC4-24: HR System not available and no local list: refused (6c2)
    @Test
    void TC_UC4_24_no_local_list_is_refused() {
        hr.available = false;

        LoginResult result = handler().logIn("E-100", PIN);

        assertEquals(LoginResult.Status.REFUSED, result.status());
        assertEquals(LoginResult.Reason.NO_LOCAL_LIST, result.reason());
    }

    // TC-UC4-25: the local list is older than the maximum age: no offline login, even with the right PIN (Contract 17, E-6)
    @Test
    void TC_UC4_25_local_list_older_than_the_maximum_age_is_refused() {
        hr.available = false;
        employees.lastUpdate = NOW.minus(Duration.ofHours(24)).minusSeconds(1);
        employees.entries.put("E-100", entry("E-100", "Test Cashier", EmployeeRole.CASHIER, true, PIN));

        LoginResult result = handler().logIn("E-100", PIN);

        assertEquals(LoginResult.Status.REFUSED, result.status());
        assertEquals(LoginResult.Reason.LOCAL_LIST_TOO_OLD, result.reason());
    }

    // TC-UC4-26: a list that is exactly as old as the maximum age is still accepted (the limit is "older than")
    @Test
    void TC_UC4_26_local_list_exactly_at_the_maximum_age_is_accepted() {
        hr.available = false;
        employees.lastUpdate = NOW.minus(Duration.ofHours(24));
        employees.entries.put("E-100", entry("E-100", "Test Cashier", EmployeeRole.CASHIER, true, PIN));

        assertEquals(LoginResult.Status.OK, handler().logIn("E-100", PIN).status());
    }

    // TC-UC4-27: the maximum age is a setting, not a fixed number (Contract 17)
    @Test
    void TC_UC4_27_maximum_age_comes_from_the_settings() {
        hr.available = false;
        settings.settings = new Settings(BigDecimal.ZERO, null, null, Duration.ofHours(1));
        employees.lastUpdate = NOW.minus(Duration.ofHours(2));
        employees.entries.put("E-100", entry("E-100", "Test Cashier", EmployeeRole.CASHIER, true, PIN));

        assertEquals(LoginResult.Reason.LOCAL_LIST_TOO_OLD, handler().logIn("E-100", PIN).reason());
    }

    // TC-UC4-28: with the local list: employee not in the list, wrong PIN, inactive, or a store manager are refused (6c1, 6c3)
    @Test
    void TC_UC4_28_local_list_refuses_unknown_wrong_pin_inactive_and_manager() {
        hr.available = false;
        employees.lastUpdate = NOW.minus(Duration.ofHours(1));
        employees.entries.put("E-100", entry("E-100", "Test Cashier", EmployeeRole.CASHIER, true, PIN));
        employees.entries.put("E-300", entry("E-300", "Former", EmployeeRole.CASHIER, false, "1111"));
        employees.entries.put("E-200", entry("E-200", "Manager", EmployeeRole.STORE_MANAGER, true, "9999"));
        SessionHandler handler = handler();

        for (LoginResult result : List.of(handler.logIn("E-999", PIN), handler.logIn("E-100", "0000"),
                handler.logIn("E-300", "1111"), handler.logIn("E-200", "9999"))) {
            assertEquals(LoginResult.Status.REFUSED, result.status());
            assertEquals(LoginResult.Reason.REJECTED, result.reason());
        }
    }

    // TC-UC4-29: the store keeps one Employee object for a cashier who logs in twice
    @Test
    void TC_UC4_29_the_same_employee_object_is_used_for_every_login() {
        SessionHandler handler = handler();
        handler.logIn("E-100", PIN);
        handler.enterOpeningCash(Money.ofCents(100));
        CashierSession first = register.currentSession();
        handler.enterClosingCash(Money.ofCents(100));
        handler.confirmCloseSession();                        // the first session is closed

        handler.logIn("E-100", PIN);
        handler.enterOpeningCash(Money.ofCents(100));

        assertSame(first.getCashier(), register.currentSession().getCashier());
        assertSame(store.findEmployee("E-100"), first.getCashier());
    }

    // =============================== Contract 18: enterOpeningCash ===============================

    // TC-UC4-30: with an accepted login the session opens with cashier, time and opening cash, and is saved locally (FR-47, BR-13, DR-09)
    @Test
    void TC_UC4_30_opening_cash_opens_the_session() {
        SessionHandler handler = handler();
        handler.logIn("E-100", PIN);

        OpeningResult result = handler.enterOpeningCash(Money.ofCents(10_000));

        assertEquals(OpeningResult.Status.OK, result.status());
        CashierSession session = register.currentSession();
        assertNotNull(session);
        assertEquals(session.getSessionID(), result.sessionID());
        assertEquals("E-100", session.getCashier().getEmployeeID());
        assertEquals(NOW, session.getStartTime());
        assertEquals(Money.ofCents(10_000), session.getOpeningCash());
        assertNull(session.getEndTime());
        assertEquals(List.of(session), sessions.opened);
    }

    // TC-UC4-31: an opening cash of 0.00 is valid (the drawer can be empty)
    @Test
    void TC_UC4_31_zero_opening_cash_is_valid() {
        SessionHandler handler = handler();
        handler.logIn("E-100", PIN);

        assertEquals(OpeningResult.Status.OK, handler.enterOpeningCash(Money.ZERO).status());
    }

    // TC-UC4-32: a negative or empty amount is rejected and nothing changes; the cashier can enter it again (8a, FR-47)
    @Test
    void TC_UC4_32_invalid_opening_cash_is_rejected() {
        SessionHandler handler = handler();
        handler.logIn("E-100", PIN);

        assertEquals(OpeningResult.Status.INVALID_AMOUNT, handler.enterOpeningCash(Money.ofCents(-1)).status());
        assertEquals(OpeningResult.Status.INVALID_AMOUNT, handler.enterOpeningCash(null).status());
        assertNull(register.currentSession());
        assertTrue(sessions.opened.isEmpty());
        assertEquals(OpeningResult.Status.OK, handler.enterOpeningCash(Money.ofCents(500)).status());
    }

    // TC-UC4-33: without an accepted login no session is opened (Contract 18 precondition)
    @Test
    void TC_UC4_33_opening_cash_without_login_is_refused() {
        OpeningResult result = handler().enterOpeningCash(Money.ofCents(10_000));

        assertEquals(OpeningResult.Status.NOT_LOGGED_IN, result.status());
        assertNull(register.currentSession());
    }

    // TC-UC4-34: the login is used once: a second opening cash needs a new login (Contract 18)
    @Test
    void TC_UC4_34_login_is_used_only_once() {
        SessionHandler handler = handler();
        handler.logIn("E-100", PIN);
        handler.enterOpeningCash(Money.ofCents(100));

        assertEquals(OpeningResult.Status.NOT_LOGGED_IN, handler.enterOpeningCash(Money.ofCents(100)).status());
        assertEquals(1, sessions.opened.size());
    }

    // TC-UC4-35: a register with an open session does not get a second one (DR-09)
    @Test
    void TC_UC4_35_second_session_is_refused() {
        SessionHandler handler = handlerWithOpenSession();
        handler.logIn("E-100", PIN);

        assertEquals(OpeningResult.Status.SESSION_ALREADY_OPEN, handler.enterOpeningCash(Money.ofCents(100)).status());
        assertEquals(1, sessions.opened.size());
    }

    // =============================== Contract 19: closeSession ===============================

    // TC-UC4-36: closing is refused while a transaction is open; the drawer stays shut (2a, FR-60)
    @Test
    void TC_UC4_36_close_is_refused_while_a_transaction_is_open() {
        SessionHandler handler = handlerWithOpenSession();
        register.currentSession().addTransaction(new OpenTransaction(false));

        CloseResult result = handler.closeSession();

        assertEquals(CloseResult.Status.REFUSED, result.status());
        assertTrue(drawer.openings.isEmpty());
    }

    // TC-UC4-37: with no open transaction the drawer opens for the closing count with the cashier's ID (FR-61, IR-14)
    @Test
    void TC_UC4_37_close_opens_the_drawer_for_the_closing_count() {
        SessionHandler handler = handlerWithOpenSession();
        register.currentSession().addTransaction(new OpenTransaction(true));

        CloseResult result = handler.closeSession();

        assertEquals(CloseResult.Status.OK, result.status());
        assertEquals(DrawerStatus.OPENED, result.drawerStatus());
        assertEquals(List.of("CLOSING_COUNT:E-100"), drawer.openings);
    }

    // TC-UC4-38: when the drawer reports an error the cashier still counts (opens it with the key, IR-14)
    @Test
    void TC_UC4_38_drawer_error_is_passed_on() {
        SessionHandler handler = handlerWithOpenSession();
        drawer.answer = DrawerStatus.ERROR;

        CloseResult result = handler.closeSession();

        assertEquals(CloseResult.Status.OK, result.status());
        assertEquals(DrawerStatus.ERROR, result.drawerStatus());
    }

    // TC-UC4-39: without an open session closeSession does nothing
    @Test
    void TC_UC4_39_close_without_session_is_refused() {
        CloseResult result = handler().closeSession();

        assertEquals(CloseResult.Status.NO_SESSION, result.status());
        assertTrue(drawer.openings.isEmpty());
    }

    // =============================== Contract 20: enterClosingCash ===============================

    // TC-UC4-40: expected cash = opening + cash received - cash refunded; the difference is counted - expected (FR-62)
    @Test
    void TC_UC4_40_closing_cash_gives_expected_cash_and_difference() {
        SessionHandler handler = handlerWithOpenSession();
        register.currentSession().addTransaction(new CashTransaction(2_500, 800));

        ClosingResult result = handler.enterClosingCash(Money.ofCents(11_600));

        assertEquals(ClosingResult.Status.OK, result.status());
        assertEquals(Money.ofCents(11_700), result.expected());        // 100.00 + 25.00 - 8.00
        assertEquals(Money.ofCents(-100), result.difference());       // 1.00 missing
        assertEquals(Money.ofCents(11_600), register.currentSession().getClosingCash());
    }

    // TC-UC4-41: a negative or empty closing cash is rejected and nothing is recorded (3a, FR-61)
    @Test
    void TC_UC4_41_invalid_closing_cash_is_rejected() {
        SessionHandler handler = handlerWithOpenSession();

        assertEquals(ClosingResult.Status.INVALID_AMOUNT, handler.enterClosingCash(Money.ofCents(-5)).status());
        assertEquals(ClosingResult.Status.INVALID_AMOUNT, handler.enterClosingCash(null).status());
        assertNull(register.currentSession().getClosingCash());
    }

    // TC-UC4-42: entering the closing cash again replaces the first value (Contract 20)
    @Test
    void TC_UC4_42_closing_cash_can_be_corrected() {
        SessionHandler handler = handlerWithOpenSession();
        handler.enterClosingCash(Money.ofCents(9_000));

        ClosingResult second = handler.enterClosingCash(Money.ofCents(10_000));

        assertEquals(Money.ZERO, second.difference());
        assertEquals(Money.ofCents(10_000), register.currentSession().getClosingCash());
    }

    // TC-UC4-43: without an open session the closing cash is refused
    @Test
    void TC_UC4_43_closing_cash_without_session_is_refused() {
        assertEquals(ClosingResult.Status.NO_SESSION, handler().enterClosingCash(Money.ofCents(100)).status());
    }

    // =============================== Contract 21: confirmCloseSession ===============================

    // TC-UC4-44: a difference of 5.00 or less closes the session normally, not to review (4a, BR-17)
    @Test
    void TC_UC4_44_small_difference_closes_without_review() {
        SessionHandler handler = handlerWithOpenSession();
        handler.enterClosingCash(Money.ofCents(9_500));                // 5.00 short: the limit itself is not reviewed
        CashierSession session = register.currentSession();

        CloseResult result = handler.confirmCloseSession();

        assertEquals(CloseResult.Status.OK, result.status());
        assertFalse(result.toReview());
        assertFalse(session.isToReview());
        assertEquals(NOW, session.getEndTime());
        assertEquals(List.of(session), sessions.closed);
        assertNull(register.currentSession());                        // the register has no open session
    }

    // TC-UC4-45: a difference larger than 5.00 marks the session to review; the cashier gets the warning (4b, FR-74)
    @Test
    void TC_UC4_45_large_difference_is_marked_to_review() {
        SessionHandler handler = handlerWithOpenSession();
        handler.enterClosingCash(Money.ofCents(10_501));                // 5.01 too much
        CashierSession session = register.currentSession();

        CloseResult result = handler.confirmCloseSession();

        assertTrue(result.toReview());
        assertTrue(session.isToReview());
        assertEquals(List.of(session), sessions.closed);
        assertNull(register.currentSession());
    }

    // TC-UC4-46: the session cannot be closed before the closing cash was entered; it stays open (Contract 21 precondition)
    @Test
    void TC_UC4_46_confirm_without_closing_cash_is_refused() {
        SessionHandler handler = handlerWithOpenSession();

        CloseResult result = handler.confirmCloseSession();

        assertEquals(CloseResult.Status.NO_CLOSING_CASH, result.status());
        assertNotNull(register.currentSession());
        assertTrue(sessions.closed.isEmpty());
    }

    // TC-UC4-47: without an open session confirmCloseSession does nothing
    @Test
    void TC_UC4_47_confirm_without_session_is_refused() {
        assertEquals(CloseResult.Status.NO_SESSION, handler().confirmCloseSession().status());
    }

    // TC-UC4-48: after the closing the same register can start a new session (the full cycle of UC4)
    @Test
    void TC_UC4_48_new_session_after_closing() {
        SessionHandler handler = handlerWithOpenSession();
        handler.enterClosingCash(Money.ofCents(10_000));
        handler.confirmCloseSession();

        handler.logIn("E-100", PIN);
        OpeningResult result = handler.enterOpeningCash(Money.ofCents(5_000));

        assertEquals(OpeningResult.Status.OK, result.status());
        assertEquals(2, sessions.opened.size());
    }

    // =============================== NFR-08: the PIN ===============================

    // TC-UC4-49: the PIN is never written to the log, whatever happens (NFR-08)
    @Test
    void TC_UC4_49_pin_is_never_logged() {
        hr.available = false;
        SessionHandler handler = handler();
        handler.startUp();
        handler.logIn("E-100", PIN);                           // refused: no local list
        handler.logIn("E-100", "0000");

        for (String warning : log.warnings) {
            assertFalse(warning.contains(PIN));
            assertFalse(warning.contains("0000"));
        }
    }

    // ---- small helpers: transactions with known state ----

    /** A transaction that is complete or not, with no cash. */
    static class OpenTransaction extends Transaction {
        OpenTransaction(boolean complete) {
            setComplete(complete);
        }

        @Override
        public Money cashReceived() {
            return Money.ZERO;
        }

        @Override
        public Money cashRefunded() {
            return Money.ZERO;
        }
    }

    /** A complete transaction with cash received and cash refunded. */
    static class CashTransaction extends Transaction {
        private final Money received;
        private final Money refunded;

        CashTransaction(long receivedCents, long refundedCents) {
            this.received = Money.ofCents(receivedCents);
            this.refunded = Money.ofCents(refundedCents);
            setComplete(true);
        }

        @Override
        public Money cashReceived() {
            return received;
        }

        @Override
        public Money cashRefunded() {
            return refunded;
        }
    }

    // =============================== W14: system status, pending refunds, reprints ===============================

    private static Instant ago(Duration age) {
        return NOW.minus(age);
    }

    // TC-UC4-150: before any call every external system is UNKNOWN with no time, and the tax default is not in use (NFR-15)
    @Test
    void TC_UC4_150_status_is_unknown_before_the_first_call() {
        SystemStatus status = handler().getSystemStatus();

        assertEquals(List.of("Payment Service", "Tax Calculator", "Accounting System", "HR System"),
                status.externalSystems().stream().map(SystemStatus.External::name).toList());
        assertTrue(status.externalSystems().stream().allMatch(e -> e.status() == SystemStatus.Availability.UNKNOWN
                && e.lastCall() == null));
        assertEquals(SystemStatus.Availability.UNKNOWN, status.storeDatabase().status());
        assertFalse(status.defaultTaxRateInUse());
        assertFalse(status.accountingWarning());
    }

    // TC-UC4-151: the status is the result of the last call, with its time, and a failed call is NOT_AVAILABLE (NFR-15, NFR-18)
    @Test
    void TC_UC4_151_status_shows_the_last_call_of_each_system() {
        board.report("Payment Service", true, ago(Duration.ofSeconds(20)));
        board.report("Accounting System", true, ago(Duration.ofMinutes(2)));
        board.report("Accounting System", false, ago(Duration.ofSeconds(30)));
        board.report("HR System", true, ago(Duration.ofSeconds(5)));

        SystemStatus status = handler().getSystemStatus();

        SystemStatus.External payment = status.externalSystems().get(0);
        assertEquals(SystemStatus.Availability.AVAILABLE, payment.status());
        assertEquals(ago(Duration.ofSeconds(20)), payment.lastCall());
        assertEquals(SystemStatus.Availability.NOT_AVAILABLE, status.externalSystems().get(2).status());
        assertEquals(SystemStatus.Availability.AVAILABLE, status.externalSystems().get(3).status());
        assertEquals(SystemStatus.Availability.UNKNOWN, status.externalSystems().get(1).status());
    }

    // TC-UC4-152: a status older than 5 minutes is UNKNOWN (system_interfaces.md §3.8)
    @Test
    void TC_UC4_152_old_status_is_unknown() {
        board.report("Payment Service", true, ago(Duration.ofMinutes(5).plusSeconds(1)));
        board.report("HR System", true, ago(Duration.ofMinutes(5)));

        SystemStatus status = handler().getSystemStatus();

        assertEquals(SystemStatus.Availability.UNKNOWN, status.externalSystems().get(0).status());
        assertEquals(SystemStatus.Availability.AVAILABLE, status.externalSystems().get(3).status());
    }

    // TC-UC4-153: when the Tax Calculator is NOT_AVAILABLE the screens must warn that the default tax rate is used (IR-05, NFR-15)
    @Test
    void TC_UC4_153_default_tax_rate_in_use_when_tax_calculator_is_down() {
        board.report("Tax Calculator", false, ago(Duration.ofSeconds(10)));

        assertTrue(handler().getSystemStatus().defaultTaxRateInUse());

        board.report("Tax Calculator", true, ago(Duration.ofSeconds(1)));
        assertFalse(handler().getSystemStatus().defaultTaxRateInUse());
    }

    // TC-UC4-154: the store database shows if it is reachable and the time of the last call that reached it (AD-05)
    @Test
    void TC_UC4_154_store_database_status_and_last_synchronisation() {
        board.report("Store database", true, ago(Duration.ofMinutes(3)));
        board.report("Store database", false, ago(Duration.ofSeconds(10)));

        SystemStatus.Store store = handler().getSystemStatus().storeDatabase();

        assertEquals(SystemStatus.Availability.NOT_AVAILABLE, store.status());
        assertEquals(ago(Duration.ofMinutes(3)), store.lastSync());
    }

    // TC-UC4-155: the accounting warning is true only when the oldest waiting record is older than 1 hour (FR-76)
    @Test
    void TC_UC4_155_accounting_warning_after_the_limit() {
        queueStatus = new QueueStatus(3, ago(Duration.ofMinutes(59)), false, null, "T-1");
        assertFalse(handler().getSystemStatus().accountingWarning());

        queueStatus = new QueueStatus(3, ago(Duration.ofMinutes(61)), false, null, "T-1");
        assertTrue(handler().getSystemStatus().accountingWarning());
    }

    // TC-UC4-162: the limit of the accounting warning is the setting accounting_warning_hours (FR-76)
    @Test
    void TC_UC4_162_accounting_warning_limit_comes_from_the_settings() {
        settings.settings = new Settings(BigDecimal.ZERO, null, null, Duration.ofHours(24), Duration.ofHours(3));

        queueStatus = new QueueStatus(1, ago(Duration.ofHours(2)), false, null, "T-1");
        assertFalse(handler().getSystemStatus().accountingWarning());

        queueStatus = new QueueStatus(1, ago(Duration.ofHours(4)), false, null, "T-1");
        assertTrue(handler().getSystemStatus().accountingWarning());
    }

    // TC-UC4-156: a queue that cannot be read gives no warning and does not make the status fail (NFR-02)
    @Test
    void TC_UC4_156_unreadable_queue_gives_no_warning() {
        SessionHandler handler = handlerWithQueue(fake(AccountingQueue.class, answers("status", a -> {
            throw new StorageException("locked");
        })));

        assertFalse(handler.getSystemStatus().accountingWarning());
    }

    // TC-UC4-157: the pending refunds come with the kind of their transaction, RETURN or RENTAL_RETURN (FR-77)
    @Test
    void TC_UC4_157_pending_refunds_have_their_kind() {
        pendingRefunds.add(new PendingRefund("RET-1", "RETURN", "F-1", Money.ofCents(2_500), "REF-1", NOW));
        pendingRefunds.add(new PendingRefund("RR-1", "RENTAL_RETURN", "F-2", Money.ofCents(4_000), null, NOW));

        List<PendingRefund> list = handler().listPendingRefunds();

        assertEquals(List.of("RETURN", "RENTAL_RETURN"), list.stream().map(PendingRefund::kind).toList());
        assertEquals("RR-1", list.get(1).transactionID());
    }

    // TC-UC4-164: the refunds refused by the Payment Service are listed with the state NEEDS_APPROVAL, and only with it (FR-77)
    @Test
    void TC_UC4_164_refused_refunds_are_listed_with_their_own_state() {
        pendingRefunds.add(new PendingRefund("RET-1", "RETURN", "F-1", Money.ofCents(2_500), "REF-1", NOW));
        refusedRefunds.add(new PendingRefund("RR-7", "RENTAL_RETURN", "F-7", Money.ofCents(4_000), null, NOW));
        SessionHandler handler = handler();

        assertEquals(List.of("RR-7"), handler.listPendingRefunds(RefundState.NEEDS_APPROVAL, 20, 0).stream()
                .map(PendingRefund::transactionID).toList());
        assertEquals(List.of("RET-1"), handler.listPendingRefunds(RefundState.PENDING, 20, 0).stream()
                .map(PendingRefund::transactionID).toList());
        assertThrows(IllegalArgumentException.class, () -> handler.listPendingRefunds(RefundState.CARD_REFUNDED, 20, 0));
        assertThrows(IllegalArgumentException.class, () -> handler.listPendingRefunds(RefundState.NEEDS_APPROVAL, 0, 0));
    }

    // TC-UC4-158: a wrong page (limit 0 or more than 100, negative offset) is refused
    @Test
    void TC_UC4_158_wrong_page_is_refused() {
        SessionHandler handler = handler();

        assertThrows(IllegalArgumentException.class, () -> handler.listPendingRefunds(0, 0));
        assertThrows(IllegalArgumentException.class, () -> handler.listPendingRefunds(101, 0));
        assertThrows(IllegalArgumentException.class, () -> handler.listPendingRefunds(20, -1));
    }

    // TC-UC4-159: a saved receipt is printed again and the printer status is the answer, also NO_PAPER (FR-17, IR-13)
    @Test
    void TC_UC4_159_reprint_receipt_gives_the_printer_status() {
        savedTransactions.add(new Sale("S-7", NOW));
        printerAnswer = PrinterStatus.NO_PAPER;

        PrinterStatus status = handler().reprintReceipt("S-7");

        assertEquals(PrinterStatus.NO_PAPER, status);
        assertEquals(List.of("S-7"), printed);
    }

    // TC-UC4-160: an unknown receipt number is not printed: NoSuchElementException (the controller answers 404)
    @Test
    void TC_UC4_160_reprint_of_unknown_receipt_fails() {
        SessionHandler handler = handler();

        assertThrows(NoSuchElementException.class, () -> handler.reprintReceipt("S-404"));
        assertTrue(printed.isEmpty());
    }

    // TC-UC4-161: the last receipt is printed again, and without any receipt there is nothing to print (FR-17)
    @Test
    void TC_UC4_161_reprint_last_receipt() {
        SessionHandler handler = handler();
        assertThrows(NoSuchElementException.class, handler::reprintLastReceipt);

        lastReceipt = new Receipt("S-9", "SALE", NOW, List.of(), Money.ZERO, Money.ZERO, Money.ZERO, false, null, null,
                null, null, null);

        assertEquals(PrinterStatus.READY, handler.reprintLastReceipt());
        assertEquals(List.of("S-9"), printed);
    }

    /** The handler of this test with another Accounting queue. */
    private SessionHandler handlerWithQueue(AccountingQueue other) {
        return new SessionHandler(register, store, catalog, hr, employees, sessions,
                fake(TransactionRepository.class, answers()), fake(ItemRepository.class, answers()), settings,
                fake(StoreDatabaseSync.class, answers()), fake(PaymentService.class, answers()),
                fake(CatalogSource.class, answers()), drawer, syncJob, log, CLOCK, Runnable::run, other, board, printer());
    }
}
