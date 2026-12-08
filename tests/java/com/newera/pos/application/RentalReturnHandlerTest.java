package com.newera.pos.application;

import static com.newera.pos.application.SaleHandlerTest.fake;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.HRSystem;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.application.interfaces.TransactionResult;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Customer;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.Transaction;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of RentalReturnHandler (UC5 main success scenario: contracts 22, 23, 26, 27, 28 and 35). The storage,
 * the external systems and the devices are fakes (DC-01).
 */
class RentalReturnHandlerTest {

    /** Today is 6 Dec 2026: a rental due on 4 Dec is 2 days late. */
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-06T10:00:00Z"), ZoneOffset.UTC);
    static final LocalDate RENTED = LocalDate.of(2026, 12, 1);

    final List<Transaction> saved = new ArrayList<>();
    final List<AccountingRecord> records = new ArrayList<>();
    final List<Receipt> printed = new ArrayList<>();
    final List<String> drawer = new ArrayList<>();
    Optional<Rental> localRental = Optional.empty();
    RentalResult storeAnswer = RentalResult.notFound();
    TaxResult taxAnswer = TaxResult.notAvailable();

    Rental rental;
    CashierSession session;
    RentalReturnHandler handler;

    /** A rental of the drill KY-0001 for 3 days (due 4 Dec), deposit 50.00, paid in cash. */
    static Rental cashRental(LocalDate rentedOn, String... serials) {
        ProductDescription drill = new ProductDescription("P-2001", "Drill", Money.ofCents(9900), 2, 1, true,
                Money.ofCents(500), Money.ofCents(5000));
        Rental r = new Rental("R01-000010", rentedOn);
        r.setCustomer(new Customer("C-000001"));
        for (String serial : serials) {
            r.addLine(new Item(serial, ItemStatus.AVAILABLE, drill));
            r.setPeriod(r.lines().size(), 3);
        }
        r.applyDefaultTaxRate(BigDecimal.ZERO);
        r.complete();
        r.setPayment(new CashPayment(r.getTotal(), rentedOn.atStartOfDay(ZoneOffset.UTC).toInstant(), r.getTotal()));
        r.setItemsRented();
        return r;
    }

    @BeforeEach
    void setUp() {
        rental = cashRental(RENTED, "KY-0001");
        TransactionRepository transactions = fake(TransactionRepository.class, Map.of(
                "nextTransactionID", args -> "R02-000160",
                "find", args -> localRental.filter(r -> r.transactionID().equals(args[0])).map(r -> (Transaction) r),
                "findOpenRentalOfItem", args -> localRental.filter(r -> r.hasItem((String) args[0])),
                "saveCompleted", args -> {
                    saved.add((Transaction) args[0]);
                    records.add((AccountingRecord) args[1]);
                    return null;
                }));
        StoreDatabaseSync sync = fake(StoreDatabaseSync.class, Map.of(
                "findOpenRentalOfItem", args -> {
                    if (storeAnswer.status() == RentalResult.Status.FOUND) {
                        localRental = Optional.of(storeAnswer.rental()); // the read-only copy (AD-05)
                    }
                    return storeAnswer;
                },
                "findTransaction", args -> storeAnswer.status() == RentalResult.Status.NOT_AVAILABLE
                        ? TransactionResult.notAvailable() : TransactionResult.notFound()));
        TaxCalculator tax = fake(TaxCalculator.class, Map.of("calculateTax", args -> taxAnswer));
        SettingsRepository settings = fake(SettingsRepository.class, Map.of(
                "current", args -> new Settings(new BigDecimal("0.10"))));
        PaymentMethods methods = new PaymentMethods(List.of(new CashPaymentMethod((reason, employeeID) -> {
            drawer.add(reason + "/" + employeeID);
            return DrawerStatus.OPENED;
        }, () -> "C7", CLOCK)));
        HRSystem hr = fake(HRSystem.class, Map.of("checkEmployee", args -> "1234".equals(args[1])
                ? EmployeeCheck.valid("M1", "Maria", EmployeeRole.STORE_MANAGER)
                : EmployeeCheck.invalid((String) args[0])));
        ManagerApproval approval = new ManagerApproval(hr, fake(EmployeeList.class, Map.of()), new Store("NewEra"));
        session = new CashierSession("S1", new Employee("C7", "Carlos", EmployeeRole.CASHIER, true),
                CLOCK.instant(), Money.ofCents(10000));
        handler = new RentalReturnHandler(session, transactions, sync, tax, settings, methods, receipt -> {
            printed.add(receipt);
            return PrinterStatus.READY;
        }, approval, CLOCK);
    }

    // TC-UC5-10: main success scenario: rental found by serial number, 2 days late, cash refund of the rest of the
    // deposit, saved with its Accounting record, receipt printed, item available, rental closed (UC5 steps 1-11)
    @Test
    void mainSuccessScenario() {
        localRental = Optional.of(rental);
        assertEquals("R02-000160", handler.makeNewRentalReturn());

        FindRentalResult found = handler.findRental("KY-0001");
        assertEquals(FindRentalResult.Status.FOUND, found.status());
        assertEquals("C-000001", found.rental().customerID());
        assertEquals(LocalDate.of(2026, 12, 4), found.rental().dueDate());

        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(100))));
        ConditionResult condition = handler.recordCondition(ItemCondition.UNDAMAGED, null);
        assertEquals(ConditionResult.Status.CALCULATED, condition.status());
        assertEquals(2, condition.daysLate());
        assertEquals(Money.ofCents(1000), condition.lateFee());
        assertEquals(Money.ofCents(100), condition.lateFeeTax());
        assertEquals(Money.ofCents(3900), condition.refundTotal());
        assertEquals(Money.ZERO, condition.amountDue());

        ConfirmResult result = handler.confirmRentalReturn();
        assertTrue(result.isSaved());
        assertEquals(RefundState.CASH_PAID, result.refund());
        assertEquals(DrawerStatus.OPENED, result.drawerStatus());
        assertEquals("R02-000160", result.receiptNumber());
        assertEquals(List.of("CASH_REFUND/C7"), drawer);
        assertEquals(1, saved.size());
        assertEquals("RENTAL_RETURN", records.get(0).getType());
        assertEquals(Money.ofCents(1100), records.get(0).getTotal());
        assertEquals(1, printed.size());
        assertEquals(ItemStatus.AVAILABLE, rental.lines().get(0).item().status());
        assertTrue(rental.isClosed());
        assertTrue(handler.currentRentalReturn().isEmpty());
        // the cash refund leaves the drawer: expected cash = opening cash - refund (UC4 close session)
        assertEquals(Money.ofCents(10000 - 3900), session.expectedCash());
    }

    // TC-UC5-11: the rental is on another register: the store database finds it (AD-05); found by receipt number too
    @Test
    void rentalOfAnotherRegister() {
        storeAnswer = RentalResult.found(rental);
        handler.makeNewRentalReturn();
        assertEquals(FindRentalResult.Status.FOUND, handler.findRental("KY-0001").status());
    }

    @Test
    void foundByReceiptNumber() {
        localRental = Optional.of(rental);
        handler.makeNewRentalReturn();
        assertEquals("KY-0001", handler.findRental("R01-000010").rental().serialNumber());
    }

    // TC-UC5-12: 5a no open rental for the code; the store database not available (409); several items out
    @Test
    void rentalNotFound() {
        handler.makeNewRentalReturn();
        assertEquals(FindRentalResult.Status.NO_OPEN_RENTAL, handler.findRental("KY-0099").status());
        storeAnswer = RentalResult.notAvailable();
        assertEquals(FindRentalResult.Status.RENTAL_NOT_AVAILABLE, handler.findRental("KY-0099").status());
        assertEquals(FindRentalResult.Status.RENTAL_NOT_AVAILABLE, handler.findRental("R09-000001").status());
        localRental = Optional.of(cashRental(RENTED, "KY-0001", "KY-0002"));
        assertEquals(FindRentalResult.Status.SERIAL_NUMBER_NEEDED, handler.findRental("R01-000010").status());
        assertNull(handler.currentRentalReturn().get().line());
    }

    // TC-UC5-13: 7a1 Tax Calculator not available: default rate and the mark; 7b amount still due
    @Test
    void defaultTaxAndAmountDue() {
        localRental = Optional.of(cashRental(LocalDate.of(2026, 11, 18), "KY-0001")); // due 21 Nov: 15 days late
        handler.makeNewRentalReturn();
        handler.findRental("KY-0001");
        ConditionResult condition = handler.recordCondition(ItemCondition.UNDAMAGED, null);
        assertTrue(condition.taxToBeCorrected());
        assertEquals(Money.ofCents(750), condition.lateFeeTax());
        assertEquals(Money.ZERO, condition.refundTotal());
        assertEquals(Money.ofCents(3250), condition.amountDue());
        // the amount due must be paid first (makePayment of 7b, W14)
        assertThrows(IllegalStateException.class, handler::confirmRentalReturn);
    }

    // TC-UC5-14: 6a damaged item: pending until a store manager confirms it; then no refund, item under maintenance
    @Test
    void damagedItem() {
        localRental = Optional.of(rental);
        handler.makeNewRentalReturn();
        handler.findRental("KY-0001");
        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(100))));
        assertEquals(ConditionResult.Status.DAMAGE_PENDING,
                handler.recordCondition(ItemCondition.DAMAGED, "broken chuck").status());
        assertThrows(IllegalStateException.class, handler::confirmRentalReturn);
        assertEquals(DamageResult.Status.NOT_APPROVED, handler.confirmDamage("M1", "0000").status());
        DamageResult confirmed = handler.confirmDamage("M1", "1234");
        assertEquals(DamageResult.Status.CONFIRMED, confirmed.status());
        assertEquals(Money.ZERO, confirmed.refundTotal());
        ConfirmResult result = handler.confirmRentalReturn();
        assertTrue(result.isSaved());
        assertNull(result.refund());
        assertTrue(drawer.isEmpty());
        assertEquals(ItemStatus.UNDER_MAINTENANCE, rental.lines().get(0).item().status());
    }

    // TC-UC5-15: cancel a rental return that is not confirmed: the rental and the item do not change (Contract 35)
    @Test
    void cancel() {
        localRental = Optional.of(rental);
        handler.makeNewRentalReturn();
        handler.findRental("KY-0001");
        handler.recordCondition(ItemCondition.UNDAMAGED, null);
        handler.cancelRentalReturn();
        assertTrue(handler.currentRentalReturn().isEmpty());
        assertFalse(session.hasOpenTransaction());
        assertFalse(rental.lines().get(0).isClosed());
        assertEquals(ItemStatus.RENTED, rental.lines().get(0).item().status());
        assertTrue(saved.isEmpty());
        assertThrows(IllegalStateException.class, handler::cancelRentalReturn);
    }
}
