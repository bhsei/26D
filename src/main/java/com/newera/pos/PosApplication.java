package com.newera.pos;

import com.newera.pos.application.AccountingSender;
import com.newera.pos.application.CashPaymentMethod;
import com.newera.pos.application.CheckPaymentMethod;
import com.newera.pos.application.CreditCardPaymentMethod;
import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.ManagerHandler;
import com.newera.pos.application.PaymentMethods;
import com.newera.pos.application.RentalHandler;
import com.newera.pos.application.RentalReturnHandler;
import com.newera.pos.application.ReturnHandler;
import com.newera.pos.application.SaleHandler;
import com.newera.pos.application.SessionHandler;
import com.newera.pos.application.StartUpResult;
import com.newera.pos.application.StoreSyncJob;
import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.AccountingSystem;
import com.newera.pos.application.interfaces.CardReader;
import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.HRSystem;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.application.interfaces.SessionRepository;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.SystemStatusBoard;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Register;
import com.newera.pos.domain.store.Store;
import com.newera.pos.technical.devices.CardReaderDriver;
import com.newera.pos.technical.devices.CashDrawerDriver;
import com.newera.pos.technical.devices.ReceiptPrinterDriver;
import com.newera.pos.technical.external.AccountingSystemAdapter;
import com.newera.pos.technical.external.CatalogSourceAdapter;
import com.newera.pos.technical.external.HRSystemAdapter;
import com.newera.pos.technical.external.PaymentServiceAdapter;
import com.newera.pos.technical.external.TaxCalculatorAdapter;
import com.newera.pos.technical.external.stub.AccountingSystemStub;
import com.newera.pos.technical.external.stub.CatalogSourceStub;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.external.stub.PaymentServiceStub;
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import com.newera.pos.technical.logging.EventLog;
import com.newera.pos.technical.logging.MemorySystemStatusBoard;
import com.newera.pos.technical.storage.JdbcStoreDatabaseSync;
import com.newera.pos.technical.storage.SqliteAccountingQueue;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteEmployeeList;
import com.newera.pos.technical.storage.SqliteItemRepository;
import com.newera.pos.technical.storage.SqliteSessionRepository;
import com.newera.pos.technical.storage.SqliteSettingsRepository;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import com.newera.pos.ui.api.ApiErrors;
import com.newera.pos.ui.api.ApiJson;
import com.newera.pos.ui.api.ManagerController;
import com.newera.pos.ui.api.RentalController;
import com.newera.pos.ui.api.RentalReturnController;
import com.newera.pos.ui.api.ReturnController;
import com.newera.pos.ui.api.SaleController;
import com.newera.pos.ui.api.SessionController;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import io.javalin.json.JavalinJackson;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Start of the POS: a small local web server (AD-02, AD-03). The screens are served from
 * src/main/resources/public and call the system API of ui.api.
 * The wiring creates, in this order, the adapters (the stubs of the external systems behind their adapters, DC-01,
 * AD-04), the devices, the repositories of the local database and the store database sync (AD-05), the payment
 * methods (AD-08), the handlers, the background jobs and the controllers, and adds the routes of each controller.
 *
 * <p>Configuration (Java system properties, {@code -Dname=value}):
 * <ul>
 *   <li>{@code pos.registerID} (default R01), {@code pos.store} (default NewEra), {@code pos.port} (default 7070);</li>
 *   <li>{@code pos.localDatabase}: the SQLite file of the register (default newera-pos-&lt;registerID&gt;.db);</li>
 *   <li>{@code pos.storeDatabase.url}, {@code pos.storeDatabase.user} and the environment variable
 *       {@code NEWERA_STORE_PASSWORD}: the store database (PostgreSQL). When it cannot be reached the POS goes on
 *       with its local copy (AD-05).</li>
 *   <li>{@code pos.demo=true}: loads the demo data (db/demo_data.sql) into a local database without products, so the
 *       POS can be shown in the browser: {@code mvn compile exec:java -Dpos.demo=true}.</li>
 * </ul>
 * The real external systems are out of scope of the project (DC-01): only the stubs are wired.
 */
public class PosApplication {

    public static final int PORT = 7070;

    private final Javalin app;
    private final StoreSyncJob storeSyncJob;
    private final ScheduledExecutorService executor;
    private final SqliteDatabase db;
    private StartUpResult startUp;
    private boolean stopped;

    private PosApplication(Javalin app, StoreSyncJob storeSyncJob, ScheduledExecutorService executor, SqliteDatabase db) {
        this.app = app;
        this.storeSyncJob = storeSyncJob;
        this.executor = executor;
        this.db = db;
    }

    public static void main(String[] args) {
        PosApplication pos = start(Integer.getInteger("pos.port", PORT));
        System.out.println("NewEra POS on http://localhost:" + pos.port() + " - start-up: " + pos.startUp.status());
    }

    /** Creates the objects, adds the routes, starts the web server on localhost and runs the start-up (Contract 16). */
    public static PosApplication start(int port) {
        Clock clock = Clock.systemDefaultZone();
        String registerID = System.getProperty("pos.registerID", "R01");
        EventLog log = new EventLog();

        // the background executor shared by the store jobs, the accounting sender and the start-up jobs (StoreSyncJob)
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "pos-background");
            thread.setDaemon(true);
            return thread;
        });

        // external systems: the stubs behind their adapters, which apply the timeouts (DC-01, AD-04, AD-07)
        // the adapters report the result of every call to the board that getSystemStatus() reads (NFR-15)
        SystemStatusBoard board = new MemorySystemStatusBoard();
        PaymentService payment = new PaymentServiceAdapter(new PaymentServiceStub(), log, PaymentServiceAdapter.TIMEOUT, board);
        TaxCalculator tax = new TaxCalculatorAdapter(new TaxCalculatorStub(), log, TaxCalculatorAdapter.TIMEOUT, board);
        HRSystem hr = new HRSystemAdapter(new HRSystemStub(), log, HRSystemAdapter.TIMEOUT, board);
        AccountingSystem accounting = new AccountingSystemAdapter(new AccountingSystemStub(), log,
                AccountingSystemAdapter.TIMEOUT, board);
        CatalogSource catalogSource = new CatalogSourceAdapter(new CatalogSourceStub(), log);

        // devices (AD-10)
        CardReader cardReader = new CardReaderDriver();
        ReceiptPrinter printer = new ReceiptPrinterDriver();
        CashDrawer drawer = new CashDrawerDriver(log, clock);

        // storage: the local database of the register and the store database (AD-05, AD-06)
        SqliteDatabase db = SqliteDatabase.open(Path.of(System.getProperty("pos.localDatabase",
                "newera-pos-" + registerID + ".db")));
        db.createSchema();
        db.ensureRegister(registerID);
        if (Boolean.getBoolean("pos.demo")) {
            loadDemoData(db);
        }
        TransactionRepository transactions = new SqliteTransactionRepository(db, registerID);
        ItemRepository items = new SqliteItemRepository(db);
        SessionRepository sessions = new SqliteSessionRepository(db, registerID);
        SettingsRepository settings = new SqliteSettingsRepository(db);
        EmployeeList employees = new SqliteEmployeeList(db, registerID);
        AccountingQueue queue = new SqliteAccountingQueue(db);
        StoreDatabaseSync sync = new JdbcStoreDatabaseSync(JdbcStoreDatabaseSync.connectionTo(
                System.getProperty("pos.storeDatabase.url", "jdbc:postgresql://localhost:5432/newera"),
                System.getProperty("pos.storeDatabase.user", "newera_pos"),
                System.getenv("NEWERA_STORE_PASSWORD")), db, registerID);

        // domain
        Store store = new Store(System.getProperty("pos.store", "NewEra"));
        Register register = new Register(registerID, clock);
        ProductCatalog catalog = new ProductCatalog(items);

        // payment methods, one per tender (AD-08)
        PaymentMethods paymentMethods = new PaymentMethods(List.of(
                new CashPaymentMethod(drawer, () -> cashierOf(register), clock),
                new CreditCardPaymentMethod(cardReader, payment, transactions, registerID, clock),
                new CheckPaymentMethod(payment, registerID, clock)));
        ManagerApproval approval = new ManagerApproval(hr, employees, store);

        // handlers: SessionHandler and ManagerHandler for the register, the others for the open cashier session
        AccountingSender accountingSender = new AccountingSender(executor, queue, accounting, log, clock);
        StoreSyncJob storeSyncJob = new StoreSyncJob(executor, sync, accountingSender, log, clock, board);
        SessionHandler sessionHandler = new SessionHandler(register, store, catalog, hr, employees, sessions,
                transactions, items, settings, sync, payment, catalogSource, drawer, storeSyncJob, log, clock, executor,
                queue, board, printer);
        ManagerHandler managerHandler = new ManagerHandler(approval, sync, items, employees, queue, catalogSource,
                settings, transactions, payment, log);
        AtomicReference<StartUpResult> startUpResult = new AtomicReference<>();       // shown by S-01 (system_interfaces.md §3.1)
        SessionScoped<SaleHandler> saleHandler = new SessionScoped<>(register, session -> new SaleHandler(session,
                transactions, catalog, tax, settings, paymentMethods, printer, approval));
        SessionScoped<ReturnHandler> returnHandler = new SessionScoped<>(register, session -> new ReturnHandler(session,
                transactions, sync, clock, paymentMethods, printer, approval, payment));
        SessionScoped<RentalHandler> rentalHandler = new SessionScoped<>(register, session -> new RentalHandler(session,
                transactions, items, sync, tax, settings, paymentMethods, printer, clock));
        SessionScoped<RentalReturnHandler> rentalReturnHandler = new SessionScoped<>(register,
                session -> new RentalReturnHandler(session, transactions, sync, tax, settings, paymentMethods, printer,
                        approval, payment, clock));

        // the web server, only on this register (AD-02), and the routes of each controller (system_interfaces.md §3)
        Javalin app = Javalin.create(config -> {
            config.staticFiles.add("/public", Location.CLASSPATH);
            config.jsonMapper(new JavalinJackson(ApiJson.mapper(), false));
        });
        ApiErrors.addTo(app);
        app.get("/api/health", ctx -> ctx.result("OK"));
        new SessionController(sessionHandler, startUpResult::get).addRoutes(app);
        new SaleController(saleHandler).addRoutes(app);
        new ReturnController(returnHandler).addRoutes(app);
        new RentalController(rentalHandler).addRoutes(app);
        new RentalReturnController(rentalReturnHandler).addRoutes(app);
        new ManagerController(managerHandler).addRoutes(app);

        PosApplication pos = new PosApplication(app, storeSyncJob, executor, db);
        Runtime.getRuntime().addShutdownHook(new Thread(pos::stop, "pos-shutdown"));
        app.start("127.0.0.1", port);

        // Contract 16: the POS program runs the start-up once, before any login (system_interfaces.md §3.1)
        pos.startUp = sessionHandler.startUp();
        startUpResult.set(pos.startUp);
        return pos;
    }

    /** The port of the web server (for the tests, which start the POS on port 0). */
    public int port() {
        return app.port();
    }

    /** The result of the start-up, shown by S-01 (system_interfaces.md §3.9). */
    public StartUpResult startUpResult() {
        return startUp;
    }

    /**
     * Stops the web server and the background jobs and closes the local database, so its file is free (on Windows a
     * file that is still open cannot be deleted). Called by the shutdown hook and by the tests; a second call does
     * nothing.
     */
    public synchronized void stop() {
        if (stopped) {
            return;
        }
        stopped = true;
        app.stop();
        storeSyncJob.shutdown();
        executor.shutdownNow();
        try {
            executor.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        db.close();
    }

    /** The demo data is loaded only once: into a local database that has no product yet (register R01). */
    private static void loadDemoData(SqliteDatabase db) {
        boolean empty = db.inTransaction(c -> SqliteDatabase.query(c, "SELECT count(*) FROM product",
                r -> r.getInt(1)).get(0) == 0);
        if (empty) {
            db.runScript("/db/demo_data.sql");
        }
    }

    /** The employee ID of the cashier of the open session, logged with each opening of the cash drawer (IR-14). */
    private static String cashierOf(Register register) {
        CashierSession session = register.currentSession();
        return session == null ? null : session.getCashier().getEmployeeID();
    }
}
