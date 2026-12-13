package com.newera.pos.application;

import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import com.newera.pos.technical.devices.ReceiptPrinterDriver;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.external.stub.PaymentServiceStub;
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteEmployeeList;
import com.newera.pos.technical.storage.SqliteItemRepository;
import com.newera.pos.technical.storage.SqliteSettingsRepository;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

/**
 * The register of the integration tests: the real handlers, the real payment methods, the stubs of the external systems
 * and the real SQLite repositories of one local database (the wiring of PosApplication without the web server). Only the
 * store database changes from one test to the next: a fake that knows nothing, or the real PostgreSQL.
 * The cashier E-100 has the open session R01-S0001 of the test data; the store manager E-200 has the PIN 9999 (HR stub).
 */
public final class RegisterFixture {

    /** 4 Dec 2026, 10:00: the day of the test data. */
    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC);

    private final SqliteDatabase db;
    private final CashierSession session = new CashierSession("R01-S0001",
            new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true), CLOCK.instant(), Money.ofCents(20000));
    private final StoreDatabaseSync sync;
    private final SqliteTransactionRepository transactions;
    private final SqliteItemRepository items;
    private final SqliteSettingsRepository settings;
    private final ProductCatalog catalog;
    private final PaymentMethods methods = new PaymentMethods(List.of(new CashPaymentMethod(
            (reason, employeeID) -> DrawerStatus.OPENED, () -> "E-100", CLOCK)));
    private final ManagerApproval approval;

    /** @param db a local database of register R01 with the schema and the test data */
    public RegisterFixture(SqliteDatabase db, StoreDatabaseSync sync) {
        this.db = db;
        this.sync = sync;
        this.transactions = new SqliteTransactionRepository(db, "R01");
        this.items = new SqliteItemRepository(db);
        this.settings = new SqliteSettingsRepository(db);
        this.catalog = new ProductCatalog(items);
        this.approval = new ManagerApproval(new HRSystemStub(), new SqliteEmployeeList(db, "R01"), new Store("NewEra"));
    }

    public SaleHandler saleHandler() {
        return saleHandler(new TaxCalculatorStub());
    }

    /** A sale handler with another Tax Calculator, for example one that does not answer. */
    public SaleHandler saleHandler(TaxCalculator tax) {
        return new SaleHandler(session, transactions, catalog, tax, settings, methods,
                new ReceiptPrinterDriver(), approval);
    }

    public ReturnHandler returnHandler() {
        return new ReturnHandler(session, transactions, sync, CLOCK, methods, new ReceiptPrinterDriver(),
                approval, new PaymentServiceStub());
    }

    public RentalHandler rentalHandler() {
        return new RentalHandler(session, transactions, items, sync, new TaxCalculatorStub(), settings, methods,
                new ReceiptPrinterDriver(), CLOCK);
    }

    public RentalReturnHandler rentalReturnHandler() {
        return new RentalReturnHandler(session, transactions, sync, new TaxCalculatorStub(), settings, methods,
                new ReceiptPrinterDriver(), approval, new PaymentServiceStub(), CLOCK);
    }

    /** One number of the local database, to check what the handlers saved. */
    public int count(String sql, Object... params) {
        return db.inTransaction(c -> SqliteDatabase.query(c, sql, r -> r.getInt(1), params).get(0));
    }

    public String text(String sql, Object... params) {
        return db.inTransaction(c -> SqliteDatabase.query(c, sql, r -> r.getString(1), params).get(0));
    }
}
