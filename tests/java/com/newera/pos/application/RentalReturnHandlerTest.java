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
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.RefundRecord;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.RentalsResult;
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
import com.newera.pos.domain.payments.CheckPayment;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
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
import com.newera.pos.domain.transactions.RentalReturn;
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
 * Unit tests of RentalReturnHandler (UC5 main success scenario: contracts 22, 23, 26, 27, 28 and 35; extensions 5b
 * and 7b: contracts 24, 25 and 4; 9b2a, 9b2b and 9c: Contract 9 and checkRefundStatus). The storage,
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
    List<Rental> storeRentals = List.of();
    TaxResult taxAnswer = TaxResult.notAvailable();
    Optional<RefundRecord> savedRefund = Optional.empty();
    PaymentResult refundStatusAnswer = PaymentResult.processing();
    final List<String> refundStatuses = new ArrayList<>();

    Rental rental;
    CashierSession session;
    RentalReturnHandler handler;

    /** A rental of the drill KY-0001 for 3 days (due 4 Dec), deposit 50.00, paid in cash. */
    static Rental cashRental(LocalDate rentedOn, String... serials) {
        return cashRental("R01-000010", rentedOn, serials);
    }

    /** The same rental with another receipt number (a rental of another register). */
    static Rental cashRental(String rentalID, LocalDate rentedOn, String... serials) {
        ProductDescription drill = new ProductDescription("P-2001", "Drill", Money.ofCents(9900), 2, 1, true,
                Money.ofCents(500), Money.ofCents(5000));
        Rental r = new Rental(rentalID, rentedOn);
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
                "findCustomer", args -> "C-000001".equals(args[0]) ? Optional.of(new Customer("C-000001")) : Optional.empty(),
                "findOpenRentalsOfCustomer", args -> localRental.stream().toList(),
                "findRefund", args -> savedRefund.filter(f -> f.transactionID().equals(args[0])),
                "addRefundStatus", args -> {
                    refundStatuses.add(args[0] + "/" + args[1] + "/" + args[2] + (args.length > 3 ? "/" + args[3] + "/" + args[4] : ""));
                    return null;
                },
                "saveCompleted", args -> {
                    saved.add((Transaction) args[0]);
                    records.add((AccountingRecord) args[1]);
                    return null;
                }));
        StoreDatabaseSync sync = fake(StoreDatabaseSync.class, Map.of(
                "findOpenRentalOfItem", args -> storeAnswer,
                "findOpenRentalsOfCustomer", args -> storeAnswer.status() == RentalResult.Status.NOT_AVAILABLE
                        ? RentalsResult.notAvailable() : RentalsResult.found(storeRentals),
                "findTransaction", args -> storeAnswer.status() == RentalResult.Status.NOT_AVAILABLE
                        ? TransactionResult.notAvailable() : TransactionResult.notFound()));
        TaxCalculator tax = fake(TaxCalculator.class, Map.of("calculateTax", args -> taxAnswer));
        SettingsRepository settings = fake(SettingsRepository.class, Map.of(
                "current", args -> new Settings(new BigDecimal("0.10"))));
        PaymentMethods methods = new PaymentMethods(List.of(new CashPaymentMethod((reason, employeeID) -> {
            drawer.add(reason + "/" + employeeID);
            return DrawerStatus.OPENED;
        }, () -> "C7", CLOCK), CHECK_NEEDS_APPROVAL));
        HRSystem hr = fake(HRSystem.class, Map.of("checkEmployee", args -> "1234".equals(args[1])
                ? EmployeeCheck.valid("M1", "Maria", EmployeeRole.STORE_MANAGER)
                : EmployeeCheck.invalid((String) args[0])));
        ManagerApproval approval = new ManagerApproval(hr, fake(EmployeeList.class, Map.of()), new Store("NewEra"));
        session = new CashierSession("S1", new Employee("C7", "Carlos", EmployeeRole.CASHIER, true),
                CLOCK.instant(), Money.ofCents(10000));
        handler = new RentalReturnHandler(session, transactions, sync, tax, settings, methods, receipt -> {
            printed.add(receipt);
            return PrinterStatus.READY;
        }, approval, fake(PaymentService.class, Map.of("refundStatus", args -> refundStatusAnswer)), CLOCK);
    }

    /** A check: its refund always waits for a store manager (9c); the real CheckPaymentMethod.refund is Yasmine's. */
    static final PaymentMethod CHECK_NEEDS_APPROVAL = new PaymentMethod() {
        @Override
        public TenderType tenderType() {
            return TenderType.CHECK;
        }

        @Override
        public PaymentOutcome pay(Transaction t, Money amount) {
            throw new UnsupportedOperationException();
        }

        @Override
        public RefundOutcome refund(String transactionID, Payment original, Money amount, String employeeID) {
            return RefundOutcome.needsApproval("check");
        }

        @Override
        public void giveUp(Transaction t) {
        }
    };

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
        assertNull(handler.currentRentalReturn().get().getRentalLine());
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
        // the amount due must be paid first (makePayment of 7b)
        assertThrows(IllegalStateException.class, handler::confirmRentalReturn);
    }

    // TC-UC5-16: 7b the customer pays the amount still due in cash; then the rental return is saved without a refund
    @Test
    void payAmountDue() {
        localRental = Optional.of(cashRental(LocalDate.of(2026, 11, 18), "KY-0001")); // 15 days late, 32.50 due
        handler.makeNewRentalReturn();
        handler.findRental("KY-0001");
        handler.recordCondition(ItemCondition.UNDAMAGED, null);
        assertEquals(PayCheck.WRONG_AMOUNT, handler.makePayment(Money.ofCents(3000), TenderType.CASH).check());
        PaymentOutcome paid = handler.makePayment(Money.ofCents(4000), TenderType.CASH);
        assertTrue(paid.isApproved());
        assertEquals(Money.ofCents(750), paid.changeDue());
        assertEquals(List.of("CASH_PAYMENT/C7"), drawer);
        assertEquals(PayCheck.ALREADY_PAID, handler.makePayment(Money.ofCents(3250), TenderType.CASH).check());
        assertThrows(IllegalStateException.class, handler::cancelRentalReturn);
        ConfirmResult result = handler.confirmRentalReturn();
        assertTrue(result.isSaved());
        assertNull(result.refund());
        assertEquals(1, saved.size());
        assertEquals(Money.ofCents(3250), saved.get(0).getPayment().getAmount());
    }

    // TC-UC5-17: 7b only: no payment before the condition is recorded, nor when nothing is still due (409)
    @Test
    void noAmountDue() {
        localRental = Optional.of(rental);
        handler.makeNewRentalReturn();
        handler.findRental("KY-0001");
        assertEquals(PayCheck.NOT_COMPLETE, handler.makePayment(Money.ofCents(100), TenderType.CASH).check());
        handler.recordCondition(ItemCondition.UNDAMAGED, null);
        assertEquals(PayCheck.NOT_COMPLETE, handler.makePayment(Money.ofCents(100), TenderType.CASH).check());
        assertTrue(drawer.isEmpty());
    }

    // TC-UC5-18: 5b the customer has no receipt and the serial number cannot be read: the cashier lists the open
    // rentals of the customer and selects one (contracts 24 and 25)
    @Test
    void rentalsOfCustomer() {
        localRental = Optional.of(rental);
        handler.makeNewRentalReturn();
        assertEquals(OpenRentalsResult.Status.CUSTOMER_NOT_FOUND, handler.findRentalsOfCustomer("C-999999").status());
        OpenRentalsResult list = handler.findRentalsOfCustomer("C-000001");
        assertEquals(OpenRentalsResult.Status.FOUND, list.status());
        assertEquals(1, list.rentals().size());
        OpenRental open = list.rentals().get(0);
        assertEquals("R01-000010", open.rentalID());
        assertEquals(List.of("Drill KY-0001"), open.items());
        assertEquals(LocalDate.of(2026, 12, 4), open.dueDate());

        assertEquals(FindRentalResult.Status.RENTAL_NOT_OPEN, handler.selectRental("R01-000099").status());
        FindRentalResult selected = handler.selectRental("R01-000010");
        assertEquals(FindRentalResult.Status.FOUND, selected.status());
        assertEquals("KY-0001", selected.rental().serialNumber());
        assertThrows(IllegalStateException.class, () -> handler.selectRental("R01-000010"));
    }

    // TC-UC5-19: 5b a rental with two items still out needs the serial number; store database down: only the
    // rentals of this register are listed
    @Test
    void rentalsOfCustomerSeveralItemsAndStoreDown() {
        localRental = Optional.of(cashRental(RENTED, "KY-0001", "KY-0002"));
        storeAnswer = RentalResult.notAvailable();
        handler.makeNewRentalReturn();
        OpenRentalsResult list = handler.findRentalsOfCustomer("C-000001");
        assertEquals(OpenRentalsResult.Status.STORE_NOT_AVAILABLE, list.status());
        assertEquals(List.of("Drill KY-0001", "Drill KY-0002"), list.rentals().get(0).items());
        assertEquals(FindRentalResult.Status.SERIAL_NUMBER_NEEDED, handler.selectRental("R01-000010").status());
    }

    // TC-UC5-26: 5b the customer also has a rental made at another register: the store database answers it and it
    // is listed and selected; the rental of this register, also sent up, is listed once
    @Test
    void rentalsOfCustomerAtAnotherRegister() {
        localRental = Optional.of(rental);
        storeRentals = List.of(cashRental(RENTED, "KY-0001"), cashRental("R02-000020", RENTED, "KY-0003"));
        handler.makeNewRentalReturn();
        OpenRentalsResult list = handler.findRentalsOfCustomer("C-000001");
        assertEquals(OpenRentalsResult.Status.FOUND, list.status());
        assertEquals(List.of("R01-000010", "R02-000020"), list.rentals().stream().map(OpenRental::rentalID).toList());
        FindRentalResult selected = handler.selectRental("R02-000020");
        assertEquals(FindRentalResult.Status.FOUND, selected.status());
        assertEquals("KY-0003", selected.rental().serialNumber());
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

    // TC-UC5-33: a rental return left without confirming it (S-09 reloaded) is cancelled by the next one, which finds the same
    // rental; the session can be closed. When its amount due is already paid it must be confirmed first (409)
    @Test
    void aNewRentalReturnCancelsTheOneThatWasNotConfirmed() {
        localRental = Optional.of(cashRental(LocalDate.of(2026, 11, 18), "KY-0001"));       // 15 days late, 32.50 due
        handler.makeNewRentalReturn();
        handler.findRental("KY-0001");
        handler.makeNewRentalReturn();
        assertEquals(1, session.getTransactions().size());
        assertEquals(FindRentalResult.Status.FOUND, handler.findRental("KY-0001").status());
        handler.cancelRentalReturn();
        assertFalse(session.hasOpenTransaction());

        handler.makeNewRentalReturn();
        handler.findRental("KY-0001");
        handler.recordCondition(ItemCondition.UNDAMAGED, null);
        handler.makePayment(Money.ofCents(4000), TenderType.CASH);
        assertThrows(IllegalStateException.class, handler::makeNewRentalReturn);
        assertTrue(handler.confirmRentalReturn().isSaved());
    }

    // TC-UC5-22: 9c the rental was paid by check: no refund at confirmRentalReturn; a store manager approves the cash
    // refund, then the rental return is saved with the approval in its CASH_PAID row (Contract 9)
    @Test
    void cashRefundApprovedBeforeTheSave() {
        Rental byCheck = rentalPaidByCheck();
        localRental = Optional.of(byCheck);
        handler.makeNewRentalReturn();
        handler.findRental("KY-0001");
        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(100))));
        handler.recordCondition(ItemCondition.UNDAMAGED, null);
        assertThrows(IllegalStateException.class, () -> handler.approveCashRefund("R02-000160", "M1", "1234", "ok"));
        ConfirmResult confirm = handler.confirmRentalReturn();
        assertEquals(ConfirmResult.Status.NEEDS_APPROVAL, confirm.status());
        assertTrue(saved.isEmpty());

        assertEquals(ConfirmResult.Status.NOT_APPROVED,
                handler.approveCashRefund("R02-000160", "M1", "0000", "check of the rental").status());
        assertTrue(drawer.isEmpty());
        ConfirmResult approved = handler.approveCashRefund("R02-000160", "M1", "1234", "check of the rental");
        assertTrue(approved.isSaved());
        assertEquals(RefundState.CASH_PAID, approved.refund());
        assertEquals(List.of("CASH_REFUND/C7"), drawer);
        assertEquals(1, saved.size());
        RentalReturn rr = (RentalReturn) saved.get(0);
        assertEquals("M1", rr.getRefund().getApprovedBy().getEmployeeID());
        assertEquals("check of the rental", rr.getRefund().getApprovalReason());
        assertEquals(Money.ofCents(3900), rr.cashRefunded());
        assertTrue(handler.currentRentalReturn().isEmpty());
        assertEquals(ItemStatus.AVAILABLE, byCheck.lines().get(0).item().status());
    }

    // TC-UC5-23: 9b2b a card refund saved as PENDING: still PROCESSING, then APPROVED (a new CARD_REFUNDED row)
    @Test
    void pendingCardRefund() {
        savedRefund = Optional.of(new RefundRecord("R02-000150-R", "R02-000150", "RENTAL_RETURN", TenderType.CREDIT_CARD,
                Money.ofCents(3900), RefundState.PENDING, null));
        assertEquals(RefundState.PENDING, handler.checkRefundStatus("R02-000150").state());
        assertTrue(refundStatuses.isEmpty());
        refundStatusAnswer = PaymentResult.approved(null, "REF-77", null);
        RefundOutcome done = handler.checkRefundStatus("R02-000150");
        assertEquals(RefundState.CARD_REFUNDED, done.state());
        assertEquals(List.of("R02-000150-R/CARD_REFUNDED/REF-77"), refundStatuses);
        assertThrows(IllegalStateException.class, () -> handler.checkRefundStatus("R02-000999"));
    }

    // TC-UC5-24: 9b2b then 9b2a: the pending card refund failed (DECLINED); the store manager approves the cash refund
    // of the saved rental return: only a CASH_PAID row with the approval, nothing saved again
    @Test
    void pendingRefundDeclinedThenCash() {
        savedRefund = Optional.of(new RefundRecord("R02-000150-R", "R02-000150", "RENTAL_RETURN", TenderType.CREDIT_CARD,
                Money.ofCents(3900), RefundState.PENDING, null));
        refundStatusAnswer = PaymentResult.declined("card closed");
        assertEquals(RefundState.NEEDS_APPROVAL, handler.checkRefundStatus("R02-000150").state());
        savedRefund = Optional.of(new RefundRecord("R02-000150-R", "R02-000150", "RENTAL_RETURN", TenderType.CREDIT_CARD,
                Money.ofCents(3900), RefundState.NEEDS_APPROVAL, null));
        ConfirmResult approved = handler.approveCashRefund("R02-000150", "M1", "1234", "card closed");
        assertEquals(RefundState.CASH_PAID, approved.refund());
        assertEquals(List.of("R02-000150-R/NEEDS_APPROVAL/null", "R02-000150-R/CASH_PAID/null/M1/card closed"),
                refundStatuses);
        assertEquals(List.of("CASH_REFUND/C7"), drawer);
        assertTrue(saved.isEmpty());
    }

    /** The rental of cashRental, but paid by check. */
    static Rental rentalPaidByCheck() {
        ProductDescription drill = new ProductDescription("P-2001", "Drill", Money.ofCents(9900), 2, 1, true,
                Money.ofCents(500), Money.ofCents(5000));
        Rental r = new Rental("R01-000010", RENTED);
        r.setCustomer(new Customer("C-000001"));
        r.addLine(new Item("KY-0001", ItemStatus.AVAILABLE, drill));
        r.setPeriod(1, 3);
        r.applyDefaultTaxRate(BigDecimal.ZERO);
        r.complete();
        r.setPayment(new CheckPayment(r.getTotal(), RENTED.atStartOfDay(ZoneOffset.UTC).toInstant(), "AUTH-1"));
        r.setItemsRented();
        return r;
    }
}
