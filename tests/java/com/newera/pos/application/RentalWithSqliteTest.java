package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalLineItem;
import com.newera.pos.domain.transactions.RentalTotals;
import com.newera.pos.technical.devices.ReceiptPrinterDriver;
import com.newera.pos.technical.external.TaxCalculatorAdapter;
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import com.newera.pos.technical.logging.EventLog;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteItemRepository;
import com.newera.pos.technical.storage.SqliteSettingsRepository;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Integration tests of UC3 Process Rental: the real RentalHandler with the real SQLite repositories, the real cash payment
 * method and the test data of register R01 (the kayak KY-0001 rented to R01-C000001 until 6 Dec 2026, the kayak KY-0002
 * available, fee 25.00 per day, deposit 100.00). Each test checks what UC3 saved in the local database, which the unit tests
 * of RentalHandler with fakes cannot show. The store database is a fake that can be down (DC-01).
 */
class RentalWithSqliteTest {

    SqliteDatabase db;
    RegisterFixture register;
    boolean storeDown;
    final List<String> removedHolds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        db = SqliteDatabase.inMemory();
        db.createSchema();
        db.runScript("/db/test_data_local.sql");
        register = new RegisterFixture(db, storeDatabase());
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    /** The store database knows no other customer or rental and holds every item; when it is down it answers NOT_AVAILABLE. */
    private StoreDatabaseSync storeDatabase() {
        return (StoreDatabaseSync) Proxy.newProxyInstance(StoreDatabaseSync.class.getClassLoader(),
                new Class<?>[] {StoreDatabaseSync.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "putHold" -> storeDown ? HoldResult.NOT_AVAILABLE : HoldResult.HELD;
                    case "removeHold" -> {
                        removedHolds.add((String) args[0]);
                        yield null;
                    }
                    case "findCustomer" -> storeDown ? CustomerResult.notAvailable() : CustomerResult.notFound();
                    case "findOpenRentalsOfCustomer" -> storeDown ? RentalsResult.notAvailable() : RentalsResult.found(List.of());
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    /** A rental handler of the same register with another clock or another Tax Calculator. */
    private RentalHandler handler(Clock clock, TaxCalculator tax) {
        CashierSession session = new CashierSession("R01-S0001", new Employee("E-100", "Test Cashier",
                EmployeeRole.CASHIER, true), clock.instant(), Money.ofCents(20000));
        PaymentMethods methods = new PaymentMethods(List.of(new CashPaymentMethod(
                (reason, employeeID) -> DrawerStatus.OPENED, () -> "E-100", clock)));
        return new RentalHandler(session, new SqliteTransactionRepository(db, "R01"), new SqliteItemRepository(db),
                storeDatabase(), tax, new SqliteSettingsRepository(db), methods, new ReceiptPrinterDriver(), clock);
    }

    // TC-UC3-INT-01: UC3 main success scenario on 4 Dec 2026: a new customer rents the kayak KY-0002 for 3 days and pays
    // 200.00 in cash; the rental, its line, the payment, the customer, the Accounting record and the record for the store
    // database are saved together, and the kayak is Rented
    @Test
    void aNewCustomerRentsTheKayakForThreeDaysWithCash() {
        RentalHandler rental = register.rentalHandler();
        String id = rental.makeNewRental();
        assertEquals("R01-000003", id);
        String customerID = rental.registerCustomer();
        assertEquals("R01-C000002", customerID);
        RentalLineResult line = rental.enterRentalItem("KY-0002");
        assertEquals(RentalLineResult.Status.ADDED, line.status());
        assertEquals(RentalLineResult.Status.PERIOD_SET, rental.selectRentalPeriod(line.lineNumber(), 3).status());
        RentalTotals totals = rental.endRental();
        assertEquals(Money.ofCents(18119), totals.total());           // 75.00 + 6.19 tax + 100.00 deposit
        PaymentOutcome paid = rental.makePayment(Money.ofCents(20000), TenderType.CASH);
        assertEquals(PaymentOutcome.Status.APPROVED, paid.status());
        assertEquals(Money.ofCents(1881), paid.changeDue());
        assertEquals(id, paid.receiptNumber());

        assertEquals("RENTAL", register.text("SELECT type FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(customerID, register.text("SELECT customer_id FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(7500, register.count("SELECT subtotal_cents FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(619, register.count("SELECT tax_cents FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(18119, register.count("SELECT total_cents FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(0, register.count("SELECT tax_to_correct FROM pos_transaction WHERE transaction_id = ?", id));

        assertEquals(3, register.count("SELECT rental_period_days FROM rental_line WHERE transaction_id = ?", id));
        assertEquals(7500, register.count("SELECT rental_fee_cents FROM rental_line WHERE transaction_id = ?", id));
        assertEquals(10000, register.count("SELECT deposit_cents FROM rental_line WHERE transaction_id = ?", id));
        assertEquals("2026-12-07", register.text("SELECT due_date FROM rental_line WHERE transaction_id = ?", id));
        assertEquals("KY-0002", register.text("SELECT serial_number FROM rental_line WHERE transaction_id = ?", id));

        assertEquals("CASH", register.text("SELECT tender FROM payment WHERE transaction_id = ?", id));
        assertEquals(18119, register.count("SELECT amount_cents FROM payment WHERE transaction_id = ?", id));
        assertEquals(20000, register.count("SELECT cash_tendered_cents FROM payment WHERE transaction_id = ?", id));
        assertEquals(1881, register.count("SELECT change_due_cents FROM payment WHERE transaction_id = ?", id));

        assertEquals(1, register.count("SELECT count(*) FROM customer WHERE customer_id = ?", customerID));
        assertEquals("RENTED", register.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertEquals(1, register.count("SELECT count(*) FROM accounting_queue WHERE transaction_id = ?", id));
        assertEquals(1, register.count("SELECT count(*) FROM store_sync_list WHERE record_id = ? AND sent_at IS NULL", id));
        assertTrue(rental.currentRental().isEmpty());
    }

    // TC-UC3-INT-02: an unknown customer, a kayak that is already rented and a cancelled rental save nothing: no transaction,
    // no line, no Accounting record, the kayak KY-0002 stays Available and its hold is removed
    @Test
    void aRefusedOrCancelledRentalSavesNothing() {
        RentalHandler rental = register.rentalHandler();
        String id = rental.makeNewRental();
        assertEquals(CustomerResult.Status.NOT_FOUND, rental.enterCustomerID("R01-C999999").status());
        RentalLineResult rented = rental.enterRentalItem("KY-0001");
        assertEquals(RentalLineResult.Status.ITEM_NOT_AVAILABLE, rented.status());
        assertEquals(RentalLineResult.Status.ADDED, rental.enterRentalItem("KY-0002").status());
        rental.cancelRental();

        assertEquals(0, register.count("SELECT count(*) FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(0, register.count("SELECT count(*) FROM rental_line WHERE transaction_id = ?", id));
        assertEquals(0, register.count("SELECT count(*) FROM accounting_queue WHERE transaction_id = ?", id));
        assertEquals(1, register.count("SELECT count(*) FROM rental_line"));                 // only the rental of the test data
        assertEquals("AVAILABLE", register.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertEquals("RENTED", register.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        assertEquals(List.of("KY-0002"), removedHolds);
        assertEquals(0, register.count("SELECT count(*) FROM local_hold WHERE serial_number = 'KY-0002'"));
        assertFalse(rental.currentRental().isPresent());
    }

    // TC-UC3-INT-03: BR-12 with the rentals saved in the local database: the customer R01-C000001 can rent on 4 Dec 2026,
    // but not on 16 Dec 2026, when the kayak KY-0001 of the test data (due 6 Dec) is overdue
    @Test
    void aCustomerWithAnOverdueRentalCannotRent() {
        RentalHandler onTime = register.rentalHandler();
        onTime.makeNewRental();
        assertEquals(CustomerResult.Status.FOUND, onTime.enterCustomerID("R01-C000001").status());
        onTime.cancelRental();

        RentalHandler late = handler(Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC), new TaxCalculatorStub());
        late.makeNewRental();
        CustomerResult overdue = late.enterCustomerID("R01-C000001");
        assertEquals(CustomerResult.Status.OVERDUE, overdue.status());
        assertEquals("R01-C000001", overdue.customer().getCustomerID());
        assertEquals(CustomerResult.Status.NOT_FOUND, late.enterCustomerID("R01-C999999").status());
    }

    // TC-UC3-INT-04: the store database is down (AD-05): the customer of the local copy can rent, the kayak is held in
    // local_hold for this rental and the rental is saved; the hold stays until the return or the next start-up (contract 16)
    @Test
    void whenTheStoreDatabaseIsDownTheKayakIsHeldLocally() {
        storeDown = true;
        RentalHandler rental = register.rentalHandler();
        String id = rental.makeNewRental();
        assertEquals(CustomerResult.Status.NOT_FOUND, rental.enterCustomerID("R01-C999999").status());
        assertEquals(CustomerResult.Status.FOUND, rental.enterCustomerID("R01-C000001").status());
        RentalLineResult line = rental.enterRentalItem("KY-0002");
        assertEquals(RentalLineResult.Status.ADDED, line.status());
        assertEquals(id, register.text("SELECT transaction_id FROM local_hold WHERE serial_number = 'KY-0002'"));

        rental.selectRentalPeriod(line.lineNumber(), 1);
        RentalTotals totals = rental.endRental();
        assertEquals(Money.ofCents(12706), totals.total());           // 25.00 + 2.06 tax + 100.00 deposit
        assertEquals(PaymentOutcome.Status.APPROVED, rental.makePayment(totals.total(), TenderType.CASH).status());

        assertEquals("R01-C000001", register.text("SELECT customer_id FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals("RENTED", register.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertEquals(id, register.text("SELECT transaction_id FROM local_hold WHERE serial_number = 'KY-0002'"));
        assertEquals(1, register.count("SELECT count(*) FROM store_sync_list WHERE record_id = ? AND sent_at IS NULL", id));
    }

    // TC-UC3-INT-05: the Tax Calculator does not answer (IR-05): the rental uses the default tax rate of the settings and is
    // saved with tax_to_correct, so the tax can be corrected later; the deposit is not taxed (BR-10)
    @Test
    void whenTheTaxCalculatorIsDownTheDefaultRateIsUsedAndMarked() {
        db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT INTO settings (setting_key, setting_value, updated_at) VALUES ('default_tax_rate', '0.0825', ?)",
                "2026-12-04T07:00:00Z"));
        TaxCalculatorStub offline = new TaxCalculatorStub();
        offline.setOffline(true);
        RentalHandler rental = handler(RegisterFixture.CLOCK,
                new TaxCalculatorAdapter(offline, new EventLog(), Duration.ofMillis(500)));
        String id = rental.makeNewRental();
        rental.registerCustomer();
        RentalLineResult line = rental.enterRentalItem("KY-0002");
        rental.selectRentalPeriod(line.lineNumber(), 3);
        RentalTotals totals = rental.endRental();
        assertTrue(totals.taxToBeCorrected());
        assertEquals(Money.ofCents(619), totals.tax());               // 8.25 % of 75.00
        assertEquals(Money.ofCents(18119), totals.total());
        assertEquals(PaymentOutcome.Status.APPROVED, rental.makePayment(Money.ofCents(20000), TenderType.CASH).status());

        assertEquals(1, register.count("SELECT tax_to_correct FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(619, register.count("SELECT tax_cents FROM pos_transaction WHERE transaction_id = ?", id));
    }

    // TC-UC3-INT-06: what a later UC3 or UC5 reads back: the saved rental is an open rental of its customer and of its kayak,
    // with the due date, fee and deposit of the line; the kayak cannot be rented again, the customer can rent again
    @Test
    void theSavedRentalIsReadBackAsAnOpenRental() {
        RentalHandler rental = register.rentalHandler();
        String id = rental.makeNewRental();
        rental.enterCustomerID("R01-C000001");
        RentalLineResult line = rental.enterRentalItem("KY-0002");
        rental.selectRentalPeriod(line.lineNumber(), 1);
        rental.makePayment(Money.ofCents(20000), TenderType.CASH);   // refused: not ended yet
        assertTrue(rental.currentRental().isPresent());
        RentalTotals totals = rental.endRental();
        assertEquals(PaymentOutcome.Status.APPROVED, rental.makePayment(totals.total(), TenderType.CASH).status());

        SqliteTransactionRepository transactions = new SqliteTransactionRepository(db, "R01");
        List<Rental> open = transactions.findOpenRentalsOfCustomer("R01-C000001");
        assertEquals(2, open.size());                                  // the kayak KY-0001 of the test data and this one
        Rental saved = transactions.findOpenRentalOfItem("KY-0002").orElseThrow();
        assertEquals(id, saved.transactionID());
        assertEquals("R01-C000001", saved.customer().getCustomerID());
        RentalLineItem savedLine = saved.lines().get(0);
        assertEquals(LocalDate.of(2026, 12, 5), savedLine.dueDate());
        assertEquals(Money.ofCents(2500), savedLine.rentalFee());
        assertEquals(Money.ofCents(10000), savedLine.deposit());
        assertFalse(savedLine.isClosed());

        RentalHandler next = register.rentalHandler();
        next.makeNewRental();
        assertEquals(CustomerResult.Status.FOUND, next.enterCustomerID("R01-C000001").status());
        assertEquals(RentalLineResult.Status.ITEM_NOT_AVAILABLE, next.enterRentalItem("KY-0002").status());
    }
}
