package com.newera.pos.application;

import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.DrawerReason;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeEntry;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.EmployeeListResult;
import com.newera.pos.application.interfaces.HRSystem;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.LocalHold;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.application.interfaces.SessionRepository;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.application.interfaces.SystemStatusBoard;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashCount;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Register;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.technical.logging.EventLog;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.concurrent.Executor;

/**
 * SessionHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * UC4 Start Up and the cashier session: contracts 16 to 21 (dsd_uc4_startUp, dsd_uc4_logIn,
 * dsd_uc4_enterOpeningCash, dsd_uc4_closeSession). The session review (Contract 29) is in ManagerHandler.
 *
 * <p>The handler uses the domain and the interfaces of application.interfaces, never an adapter class (AD-01).
 * The PIN is only a parameter of the checks: it is never stored, logged or returned (NFR-08).
 * The work that must not delay the login screen (NFR-02) is given to the {@code background} executor, and the periodic
 * jobs to the {@link StoreSyncJob}.
 */
public class SessionHandler {

    // the state of the login in progress: the cashier waits here for the opening cash (DSD logIn)
    private Employee pendingCashier;

    private final Register register;
    private final Store store;
    private final ProductCatalog catalog;
    private final HRSystem hr;
    private final EmployeeList employees;
    private final SessionRepository sessions;
    private final TransactionRepository transactions;
    private final ItemRepository items;
    private final SettingsRepository settings;
    private final StoreDatabaseSync sync;
    private final PaymentService payment;
    private final CatalogSource catalogSource;
    private final CashDrawer drawer;
    private final StoreSyncJob storeSyncJob;
    private final EventLog log;
    private final Clock clock;
    private final Executor background;
    private final AccountingQueue accountingQueue;
    private final SystemStatusBoard board;
    private final ReceiptPrinter printer;

    /** Names of the systems on the board (the adapters and StoreSyncJob report their calls under these names). */
    static final List<String> EXTERNAL_SYSTEMS = List.of("Payment Service", "Tax Calculator", "Accounting System", "HR System");
    static final String STORE_DATABASE = StoreSyncJob.STORE_DATABASE;
    /** A status older than this is shown as UNKNOWN (system_interfaces.md §3.8). */
    static final Duration STATUS_MAX_AGE = Duration.ofMinutes(5);
    /** The page of the list of pending refunds when the request gives no limit (system_interfaces.md §2). */
    static final int DEFAULT_LIMIT = 20;

    public SessionHandler(Register register, Store store, ProductCatalog catalog, HRSystem hr,
                          EmployeeList employees, SessionRepository sessions, TransactionRepository transactions,
                          ItemRepository items, SettingsRepository settings, StoreDatabaseSync sync,
                          PaymentService payment, CatalogSource catalogSource, CashDrawer drawer,
                          StoreSyncJob storeSyncJob, EventLog log, Clock clock, Executor background,
                          AccountingQueue accountingQueue, SystemStatusBoard board, ReceiptPrinter printer) {
        this.register = register;
        this.store = store;
        this.catalog = catalog;
        this.hr = hr;
        this.employees = employees;
        this.sessions = sessions;
        this.transactions = transactions;
        this.items = items;
        this.settings = settings;
        this.sync = sync;
        this.payment = payment;
        this.catalogSource = catalogSource;
        this.drawer = drawer;
        this.storeSyncJob = storeSyncJob;
        this.log = log;
        this.clock = clock;
        this.background = background;
        this.accountingQueue = accountingQueue;
        this.board = board;
        this.printer = printer;
    }

    // ------------------------------------------------------------------------------------------------
    // Contract 16: startUp
    // ------------------------------------------------------------------------------------------------

    /**
     * Contract 16 (UC4 steps 1-4, extensions *a, 2a, 3a, 3b): checks that the catalog and the stored data are
     * available, ends a session that a failure left open, starts the background jobs and answers at once.
     */
    public StartUpResult startUp() {
        // 2a: the product catalog and the stored data must be available
        boolean catalogAvailable = catalog.isAvailable();
        Optional<CashierSession> interrupted = Optional.empty();
        boolean storedDataAvailable = true;
        try {
            interrupted = sessions.findOpen();
        } catch (StorageException e) {
            storedDataAvailable = false;
            log.logWarning("stored data not available at start-up", e.getMessage());
        }
        if (!catalogAvailable || !storedDataAvailable) {
            return StartUpResult.error();
        }

        // *a: a session of this register that was still open after a failure ends now, as interrupted (FR-63)
        interrupted.ifPresent(s -> {
            s.interrupt(clock.instant());
            sessions.close(s);
        });

        // periodic jobs (accounting sender, copy of the master data, sending of the waiting records): start() only
        // schedules them on the shared executor and returns at once (NFR-02, AD-05, AD-07)
        runStep("scheduling of the store jobs", storeSyncJob::start);
        // one-time jobs of the start-up, given to the background executor
        runInBackground("start-up jobs", this::backgroundStartUp);

        return StartUpResult.ok(register.getRegisterID());
    }

    /** The jobs of the background thread of the DSD, in its order. Each one is protected from the others' failure. */
    private void backgroundStartUp() {
        runStep("voiding of open authorizations", this::voidOpenAuthorizations);
        runStep("release of old holds", this::releaseOldHolds);
        runStep("refresh of the employee list", this::refreshEmployeeList);
        runStep("catalog import", this::importCatalog);
    }

    /** IR-15: a card authorization left open by a failure is voided; one that cannot be voided is tried again later. */
    private void voidOpenAuthorizations() {
        for (String transactionID : transactions.findOpenAuthorizations()) {
            PaymentResult result = payment.voidAuthorization(transactionID);
            if (result.status() != PaymentResult.Status.NOT_AVAILABLE) {
                transactions.deleteOpenAuthorization(transactionID);
            }
        }
    }

    /**
     * Contract 16 (review #71 F-8): the holds that this register made (local_hold) are released when their rental
     * is not open any more. After a crash a rental that was still being created was never saved, so it is not open.
     */
    private void releaseOldHolds() {
        for (LocalHold hold : items.localHolds()) {
            Optional<Rental> open = transactions.findOpenRentalOfItem(hold.serialNumber());
            boolean rentalIsOpen = open.isPresent() && hold.transactionID().equals(open.get().transactionID());
            if (!rentalIsOpen) {
                items.removeLocalHold(hold.serialNumber());
                sync.removeHold(hold.serialNumber(), hold.transactionID());
            }
        }
    }

    /** FR-46, IR-09: after a successful connection the local copy of the employee list is replaced. */
    private void refreshEmployeeList() {
        EmployeeListResult list = hr.employeeList();
        if (list.status() == EmployeeListResult.Status.OK) {
            employees.replaceAll(list.employees());
        }
    }

    /**
     * IR-17: a new catalog export file is written to the store database. In every case except VALID with
     * StoreResult OK the previous catalog is kept. (The import never changes a Rented item: that is a rule of the
     * store database, Contract 16.) There is no store manager at start-up (null).
     */
    private void importCatalog() {
        Settings current = settings.current();
        CatalogImport result = catalogSource.importCatalog(current.exportFile(), current.lastCatalogFile());
        switch (result.status()) {
            case VALID -> {
                StoreResult written = sync.writeCatalog(result.catalog(), result.file(), null);
                if (written == StoreResult.NOT_AVAILABLE) {
                    log.logWarning("catalog not written: store database not available", null);
                }
            }
            case REJECTED, NOT_AVAILABLE -> log.logWarning("catalog export not imported", result.reason());
            case NO_NEW_FILE -> { /* nothing to import */ }
        }
    }

    // ------------------------------------------------------------------------------------------------
    // Contract 17: logIn
    // ------------------------------------------------------------------------------------------------

    /**
     * Contract 17 (UC4 steps 5-7, extensions 6a, 6b, 6c): checks the employee and the PIN with the HR System; when
     * it is not available, with the local employee list if that list is not older than the maximum age.
     * Nothing is created: the cashier only waits for the opening cash (no CashierSession exists yet).
     */
    public LoginResult logIn(String employeeID, String pin) {
        EmployeeCheck answer = hr.checkEmployee(employeeID, pin);
        switch (answer.status()) {
            case VALID -> {
                // the HR System answered: only a cashier is accepted; a store manager is refused as in 6a
                if (answer.role() != EmployeeRole.CASHIER) {
                    return LoginResult.refused(LoginResult.Reason.REJECTED);
                }
                pendingCashier = knownEmployee(employeeID, answer.name());
                return LoginResult.ok(pendingCashier.getName(), false, null);
            }
            case INVALID -> {
                // not found, not active or wrong PIN (6a, 6b)
                return LoginResult.refused(LoginResult.Reason.REJECTED);
            }
            default -> {
                return logInWithLocalList(employeeID, pin);
            }
        }
    }

    /** 6c: the HR System is not available. The local list is used only if it exists and is recent enough. */
    private LoginResult logInWithLocalList(String employeeID, String pin) {
        Optional<Instant> lastUpdate = employees.lastUpdate();
        if (lastUpdate.isEmpty()) {
            return LoginResult.refused(LoginResult.Reason.NO_LOCAL_LIST);                  // 6c2
        }
        Duration age = Duration.between(lastUpdate.get(), clock.instant());
        if (age.compareTo(settings.current().maxEmployeeListAge()) > 0) {
            return LoginResult.refused(LoginResult.Reason.LOCAL_LIST_TOO_OLD);             // E-6: "HR System not available"
        }
        Optional<EmployeeEntry> entry = employees.find(employeeID);
        if (entry.isEmpty()) {
            return LoginResult.refused(LoginResult.Reason.REJECTED);                       // 6c1
        }
        // the PIN is compared with the salted hash; a wrong PIN is refused as in 6b (6c3)
        if (!entry.get().isActiveCashier() || !entry.get().pinMatches(pin)) {
            return LoginResult.refused(LoginResult.Reason.REJECTED);
        }
        pendingCashier = knownEmployee(employeeID, entry.get().name());
        return LoginResult.ok(pendingCashier.getName(), true, lastUpdate.get());
    }

    /** The cashier as an Employee of the store; the store learns the employee on the first login. */
    private Employee knownEmployee(String employeeID, String name) {
        Employee known = store.findEmployee(employeeID);
        if (known != null) {
            return known;
        }
        return store.addEmployee(new Employee(employeeID, name, EmployeeRole.CASHIER, true));
    }

    // ------------------------------------------------------------------------------------------------
    // Contract 18: enterOpeningCash
    // ------------------------------------------------------------------------------------------------

    /**
     * Contract 18 (UC4 steps 8-10, extension 8a): opens the cashier session of the cashier whose login was accepted.
     * The session is saved in the local database; it reaches the store database later (AD-05).
     */
    public OpeningResult enterOpeningCash(Money amount) {
        Employee cashier = pendingCashier;
        if (cashier == null) {
            return OpeningResult.of(OpeningResult.Status.NOT_LOGGED_IN);
        }
        if (isNotValid(amount)) {
            return OpeningResult.of(OpeningResult.Status.INVALID_AMOUNT);                  // 8a, nothing changes
        }
        if (register.currentSession() != null) {
            return OpeningResult.of(OpeningResult.Status.SESSION_ALREADY_OPEN);            // DR-09
        }
        CashierSession session = register.openSession(cashier, amount);
        pendingCashier = null;
        sessions.open(session);
        return OpeningResult.ok(session.getSessionID());
    }

    // ------------------------------------------------------------------------------------------------
    // Contracts 19, 20, 21: close the session
    // ------------------------------------------------------------------------------------------------

    /**
     * Contract 19 (FR-60): refused while a sale, return, rental or rental return of the session is open (2a);
     * otherwise the cash drawer is opened for the closing count. The driver logs the opening (IR-14).
     */
    public CloseResult closeSession() {
        CashierSession session = register.currentSession();
        if (session == null) {
            return CloseResult.of(CloseResult.Status.NO_SESSION);
        }
        if (session.hasOpenTransaction()) {
            return CloseResult.of(CloseResult.Status.REFUSED);
        }
        DrawerStatus status = drawer.open(DrawerReason.CLOSING_COUNT, session.getCashier().getEmployeeID());
        return CloseResult.drawerOpened(status);
    }

    /** Contract 20 (FR-61, FR-62): records the counted cash and shows the expected cash and the difference. */
    public ClosingResult enterClosingCash(Money amount) {
        if (isNotValid(amount)) {
            return ClosingResult.of(ClosingResult.Status.INVALID_AMOUNT);                  // 3a, nothing changes
        }
        CashierSession session = register.currentSession();
        if (session == null) {
            return ClosingResult.of(ClosingResult.Status.NO_SESSION);
        }
        CashCount count = session.recordClosingCash(amount);
        return ClosingResult.ok(count.expected(), count.difference());
    }

    /**
     * Contract 21 (FR-63, FR-74, BR-17): closes the session. A difference larger than 5.00 marks it to review (4b).
     * The session is saved in the local database; it reaches the store database later (AD-05).
     */
    public CloseResult confirmCloseSession() {
        CashierSession session = register.currentSession();
        if (session == null) {
            return CloseResult.of(CloseResult.Status.NO_SESSION);
        }
        if (session.getClosingCash() == null) {
            return CloseResult.of(CloseResult.Status.NO_CLOSING_CASH);
        }
        boolean toReview = session.close(clock.instant());
        sessions.close(session);
        register.endSession();
        return CloseResult.closed(toReview);
    }

    // ------------------------------------------------------------------------------------------------
    // Not part of contracts 16 to 21: system status, pending refunds, reprints (read only, no contract)
    // ------------------------------------------------------------------------------------------------

    /**
     * NFR-15, FR-76 (system_interfaces.md §3.8): the result of the last call to each external system and to the store
     * database. It calls no system: it reads the board, so the menu never waits (NFR-02, NFR-18).
     */
    public SystemStatus getSystemStatus() {
        Instant now = clock.instant();
        List<SystemStatus.External> externals = EXTERNAL_SYSTEMS.stream().map(name -> {
            Optional<SystemStatusBoard.Call> call = board.last(name);
            return new SystemStatus.External(name, availability(call, now), call.map(SystemStatusBoard.Call::at).orElse(null));
        }).toList();
        boolean taxDefaultInUse = externals.get(1).status() == SystemStatus.Availability.NOT_AVAILABLE;   // IR-05
        Optional<SystemStatusBoard.Call> store = board.last(STORE_DATABASE);
        SystemStatus.Store storeStatus = new SystemStatus.Store(availability(store, now),
                store.map(SystemStatusBoard.Call::lastSuccess).orElse(null));
        return new SystemStatus(externals, taxDefaultInUse, storeStatus, accountingWarning(now));
    }

    private static SystemStatus.Availability availability(Optional<SystemStatusBoard.Call> call, Instant now) {
        if (call.isEmpty() || Duration.between(call.get().at(), now).compareTo(STATUS_MAX_AGE) > 0) {
            return SystemStatus.Availability.UNKNOWN;
        }
        return call.get().available() ? SystemStatus.Availability.AVAILABLE : SystemStatus.Availability.NOT_AVAILABLE;
    }

    /** FR-76: true when the oldest waiting record is older than the limit; a queue that cannot be read gives no warning. */
    private boolean accountingWarning(Instant now) {
        try {
            Instant oldest = accountingQueue.status().oldestQueuedAt();
            return oldest != null && Duration.between(oldest, now).compareTo(settings.current().accountingWarningAge()) > 0;
        } catch (StorageException e) {
            return false;
        }
    }

    /**
     * FR-77, FR-26, FR-55: the returns and rental returns of this register with a card refund that is still PENDING or
     * that the Payment Service refused (NEEDS_APPROVAL); another state is an IllegalArgumentException (400).
     */
    public List<PendingRefund> listPendingRefunds(RefundState status, int limit, int offset) {
        if (status != RefundState.PENDING && status != RefundState.NEEDS_APPROVAL) {
            throw new IllegalArgumentException("Only the states PENDING and NEEDS_APPROVAL can be listed");
        }
        if (limit < 1 || limit > ManagerHandler.MAX_LIMIT || offset < 0) {
            throw new IllegalArgumentException("The limit must be between 1 and " + ManagerHandler.MAX_LIMIT
                    + " and the offset 0 or more");
        }
        return transactions.findRefundsInState(status, limit, offset);
    }

    /** The pending refunds (state PENDING). */
    public List<PendingRefund> listPendingRefunds(int limit, int offset) {
        return listPendingRefunds(RefundState.PENDING, limit, offset);
    }

    /** The first page of the pending refunds. */
    public List<PendingRefund> listPendingRefunds() {
        return listPendingRefunds(DEFAULT_LIMIT, 0);
    }

    /**
     * FR-17, FR-29, FR-59: prints the receipt of a saved transaction of any type again (the receipt number is the transaction ID). The transaction
     * is already saved, so a printer that fails (NO_PAPER, ERROR) changes nothing. NoSuchElementException (404) when this
     * register has no such transaction.
     */
    public PrinterStatus reprintReceipt(String receiptNumber) {
        Receipt receipt = transactions.findReceipt(receiptNumber)
                .orElseThrow(() -> new NoSuchElementException("No receipt " + receiptNumber));
        return printer.print(receipt);
    }

    /** FR-17: prints the last receipt of this register again. NoSuchElementException (404) when there is none yet. */
    public PrinterStatus reprintLastReceipt() {
        Receipt receipt = transactions.lastReceipt().orElseThrow(() -> new NoSuchElementException("No receipt yet"));
        return printer.print(receipt);
    }

    // ------------------------------------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------------------------------------

    /** An amount that is empty or negative is not valid (8a, 3a). */
    private static boolean isNotValid(Money amount) {
        return amount == null || amount.isNegative();
    }

    /** Gives a job to the background executor; a failure of the job is logged and never reaches the caller. */
    private void runInBackground(String what, Runnable job) {
        background.execute(() -> runStep(what, job));
    }

    private void runStep(String what, Runnable job) {
        try {
            job.run();
        } catch (RuntimeException e) {
            // never log a PIN or card data (NFR-08): only the name of the step and the type of the error
            log.logWarning("start-up job failed: " + what, e.getClass().getSimpleName());
        }
    }
}
