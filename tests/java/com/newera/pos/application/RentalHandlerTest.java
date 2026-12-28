package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Transaction;
import com.newera.pos.domain.transactions.Customer;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalTotals;
import com.newera.pos.domain.transactions.TaxRequest;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of RentalHandler (UC3, contracts 10 to 15 and cancelRental). The storage and the external systems are
 * fakes (DC-01): a fake answers the methods named in its map and fails on any other call.
 */
class RentalHandlerTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
    static final Clock CLOCK = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    /** A fake of an interface: the answers by method name; any other method is a test error. */
    @SuppressWarnings("unchecked")
    static <T> T fake(Class<T> type, Map<String, Function<Object[], Object>> answers) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            Function<Object[], Object> answer = answers.get(method.getName());
            if (answer == null) {
                throw new UnsupportedOperationException("not expected in this test: " + method.getName());
            }
            return answer.apply(args);
        });
    }

    static Item drill(String serial, ItemStatus status) {
        ProductDescription p = new ProductDescription("P-DRILL", "Drill", Money.ofCents(9900), 3, 1, true,
                Money.ofCents(500), Money.ofCents(2000));
        return new Item(serial, status, p);
    }

    /** Everything a handler needs, with the answers of the usual day; a test changes what it needs. */
    static class Setup {
        Map<String, Item> itemsBySerial = new HashMap<>();
        Map<String, Customer> localCustomers = new HashMap<>();
        Map<String, CustomerResult> remoteCustomers = new HashMap<>();
        List<Rental> localOpenRentals = new ArrayList<>();
        HoldResult holdAnswer = HoldResult.HELD;
        TaxResult taxAnswer;
        List<String> holds = new ArrayList<>();
        List<String> removedHolds = new ArrayList<>();
        List<String> localHolds = new ArrayList<>();
        List<String> removedLocalHolds = new ArrayList<>();
        TaxRequest lastTaxRequest;
        List<Transaction> saved = new ArrayList<>();
        List<AccountingRecord> records = new ArrayList<>();
        List<Receipt> printed = new ArrayList<>();
        List<PaymentMethod> extraMethods = new ArrayList<>();
        CashierSession session = new CashierSession("S1", new Employee("C7", "Carlos", EmployeeRole.CASHIER, true),
                CLOCK.instant(), Money.ofCents(10000));

        RentalHandler handler() {
            TransactionRepository transactions = fake(TransactionRepository.class, Map.of(
                    "nextTransactionID", a -> "R01-000001",
                    "nextCustomerID", a -> "R01-000007",
                    "findCustomer", a -> Optional.ofNullable(localCustomers.get((String) a[0])),
                    "findOpenRentalsOfCustomer", a -> localOpenRentals,
                    "saveCompleted", a -> { saved.add((Transaction) a[0]); records.add((AccountingRecord) a[1]); return null; }));
            ItemRepository items = fake(ItemRepository.class, Map.of(
                    "findItem", a -> Optional.ofNullable(itemsBySerial.get((String) a[0])),
                    "addLocalHold", a -> { localHolds.add((String) a[0]); return null; },
                    "removeLocalHold", a -> { removedLocalHolds.add((String) a[0]); return null; }));
            StoreDatabaseSync sync = fake(StoreDatabaseSync.class, Map.of(
                    "putHold", a -> { holds.add((String) a[0]); return holdAnswer; },
                    "removeHold", a -> { removedHolds.add((String) a[0]); return null; },
                    "findCustomer", a -> remoteCustomers.getOrDefault((String) a[0], CustomerResult.notAvailable()),
                    "findOpenRentalsOfCustomer", a -> RentalsResult.notAvailable()));
            TaxCalculator tax = fake(TaxCalculator.class, Map.of(
                    "calculateTax", a -> { lastTaxRequest = (TaxRequest) a[0]; return taxAnswer; }));
            SettingsRepository settings = fake(SettingsRepository.class, Map.of(
                    "current", a -> new Settings(new BigDecimal("0.10"))));
            List<PaymentMethod> methods = new ArrayList<>(List.of(
                    new CashPaymentMethod((reason, employeeID) -> DrawerStatus.OPENED, () -> "C7", CLOCK)));
            methods.addAll(extraMethods);
            return new RentalHandler(session, transactions, items, sync, tax, settings, new PaymentMethods(methods),
                    receipt -> { printed.add(receipt); return PrinterStatus.READY; }, CLOCK);
        }
    }

    /** A card method with scripted answers: it records the rentals it was asked to give up. */
    static class ScriptedCard implements PaymentMethod {
        PaymentOutcome answer;
        final List<Transaction> givenUp = new ArrayList<>();

        ScriptedCard(PaymentOutcome answer) {
            this.answer = answer;
        }

        @Override
        public TenderType tenderType() {
            return TenderType.CREDIT_CARD;
        }

        @Override
        public PaymentOutcome pay(Transaction t, Money amount) {
            return answer;
        }

        @Override
        public RefundOutcome refund(String transactionID, Payment original, Money amount, String employeeID) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void giveUp(Transaction t) {
            givenUp.add(t);
        }
    }

    /** A rental of one drill for 3 days that is ended: fee 15.00, tax 1.50, deposit 20.00, total 36.50. */
    static RentalHandler endedRental(Setup s) {
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        s.taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(150))));
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        h.selectRentalPeriod(1, 3);
        h.endRental();
        return h;
    }

    // TC-UC3-22: Cash payment: change due, the item is Rented, the rental and its Accounting record are saved, the
    // receipt shows the serial number, period, due date and the deposit apart
    @Test
    void cashPaymentRentsTheItemsSavesTheRentalAndPrintsTheReceipt() {
        Setup s = new Setup();
        RentalHandler h = endedRental(s);
        PaymentOutcome out = h.makePayment(Money.ofCents(4000), TenderType.CASH);
        assertTrue(out.isApproved());
        assertEquals(Money.ofCents(350), out.changeDue());
        assertEquals("R01-000001", out.receiptNumber());
        assertEquals(PrinterStatus.READY, out.printerStatus());
        assertEquals(ItemStatus.RENTED, s.itemsBySerial.get("S1").status());
        assertEquals(1, s.saved.size());
        assertEquals("RENTAL", s.records.get(0).getType());
        assertEquals(Money.ofCents(3650), s.records.get(0).getTotal());
        Receipt r = s.printed.get(0);
        assertEquals(Money.ofCents(3650), r.getTotal());
        assertEquals(2, r.getLines().size());
        assertTrue(r.getLines().get(0).description().contains("serial S1"));
        assertEquals(Money.ofCents(2000), r.getLines().get(1).subtotal());
    }

    // TC-UC3-23: Payment refused before the end and for a cash amount lower than the total; nothing is saved
    @Test
    void paymentIsRefusedBeforeTheRentalIsEndedAndForAWrongAmount() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        h.selectRentalPeriod(1, 1);
        assertEquals(PaymentOutcome.Status.REFUSED, h.makePayment(Money.ofCents(5000), TenderType.CASH).status());
        s.taxAnswer = TaxResult.notAvailable();
        h.endRental();
        assertEquals(PaymentOutcome.Status.REFUSED, h.makePayment(Money.ofCents(100), TenderType.CASH).status());
        assertTrue(s.saved.isEmpty());
        assertEquals(ItemStatus.AVAILABLE, s.itemsBySerial.get("S1").status());
    }

    // TC-UC3-24: Card declined: the rental stays open, nothing is saved, cash can be used
    @Test
    void declinedCardKeepsTheRentalOpenAndSavesNothing() {
        Setup s = new Setup();
        s.extraMethods.add(new ScriptedCard(PaymentOutcome.declined("insufficient funds")));
        RentalHandler h = endedRental(s);
        PaymentOutcome out = h.makePayment(Money.ofCents(3650), TenderType.CREDIT_CARD);
        assertEquals(PaymentOutcome.Status.DECLINED, out.status());
        assertTrue(s.saved.isEmpty());
        assertEquals(ItemStatus.AVAILABLE, s.itemsBySerial.get("S1").status());
        assertTrue(h.makePayment(Money.ofCents(4000), TenderType.CASH).isApproved());
    }

    // TC-UC3-25: Card without an answer, then cash: the card is voided first
    @Test
    void cardWithoutAnAnswerIsVoidedBeforeAnotherTenderIsUsed() {
        Setup s = new Setup();
        ScriptedCard card = new ScriptedCard(PaymentOutcome.notAvailable());
        s.extraMethods.add(card);
        RentalHandler h = endedRental(s);
        assertEquals(PaymentOutcome.Status.NOT_AVAILABLE, h.makePayment(Money.ofCents(3650), TenderType.CREDIT_CARD).status());
        assertTrue(card.givenUp.isEmpty());
        assertTrue(h.makePayment(Money.ofCents(3650), TenderType.CASH).isApproved());
        assertEquals(1, card.givenUp.size());
    }

    // TC-UC3-26: Cancel after a card without an answer: the card is voided and the hold removed
    @Test
    void cancelAfterACardWithoutAnAnswerVoidsTheCard() {
        Setup s = new Setup();
        ScriptedCard card = new ScriptedCard(PaymentOutcome.notAvailable());
        s.extraMethods.add(card);
        RentalHandler h = endedRental(s);
        h.makePayment(Money.ofCents(3650), TenderType.CREDIT_CARD);
        h.cancelRental();
        assertEquals(1, card.givenUp.size());
        assertEquals(List.of("S1"), s.removedHolds);
    }

    // TC-UC3-27: The rental in progress is known until it is paid
    @Test
    void currentRentalIsTheRentalInProgress() {
        Setup s = new Setup();
        RentalHandler h = endedRental(s);
        assertEquals("R01-000001", h.currentRental().orElseThrow().transactionID());
        h.makePayment(Money.ofCents(4000), TenderType.CASH);
        assertTrue(h.currentRental().isEmpty());
    }

    // TC-UC3-28: Only one rental at a time: a rental left without paying it (back from S-08) is cancelled by the next one (D-9)
    @Test
    void onlyOneRentalAtATime() {
        Setup s = new Setup();
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.makeNewRental();
        assertEquals(1, s.session.getTransactions().size());
        h.cancelRental();
        assertFalse(s.session.hasOpenTransaction());

        // the card of the rental that was left got no answer: it is voided and the hold is removed, as in cancelRental (IR-15)
        Setup unanswered = new Setup();
        ScriptedCard card = new ScriptedCard(PaymentOutcome.notAvailable());
        unanswered.extraMethods.add(card);
        RentalHandler left = endedRental(unanswered);
        left.makePayment(Money.ofCents(3650), TenderType.CREDIT_CARD);
        assertTrue(card.givenUp.isEmpty());
        left.makeNewRental();
        assertEquals(1, card.givenUp.size());
        assertEquals(List.of("S1"), unanswered.removedHolds);
        assertEquals(1, unanswered.session.getTransactions().size());
    }

    // TC-UC3-29: No rental outside an open cashier session
    @Test
    void noRentalOutsideAnOpenSession() {
        Setup s = new Setup();
        RentalHandler h = s.handler();
        s.session.recordClosingCash(Money.ofCents(10000));
        s.session.close(CLOCK.instant());
        assertThrows(IllegalStateException.class, h::makeNewRental);
    }

    // TC-UC3-30: The operations need a rental in progress
    @Test
    void operationsNeedARentalInProgress() {
        RentalHandler h = new Setup().handler();
        assertThrows(IllegalStateException.class, () -> h.enterRentalItem("S1"));
        assertThrows(IllegalStateException.class, h::endRental);
    }

    // TC-UC3-31: A customer of the local copy is accepted
    @Test
    void knownCustomerInTheLocalCopyIsAccepted() {
        Setup s = new Setup();
        s.localCustomers.put("C-1", new Customer("C-1"));
        RentalHandler h = s.handler();
        h.makeNewRental();
        CustomerResult r = h.enterCustomerID("C-1");
        assertEquals(CustomerResult.Status.FOUND, r.status());
        assertEquals(new Customer("C-1"), r.customer());
    }

    // TC-UC3-32: A customer of another register is found in the store database
    @Test
    void customerRegisteredAtAnotherRegisterIsFoundInTheStoreDatabase() {
        Setup s = new Setup();
        s.remoteCustomers.put("C-2", CustomerResult.found(new Customer("C-2")));
        RentalHandler h = s.handler();
        h.makeNewRental();
        assertEquals(CustomerResult.Status.FOUND, h.enterCustomerID("C-2").status());
    }

    // TC-UC3-33: 4a: unknown customer, also when the store database is not available
    @Test
    void unknownCustomerIsRefusedAlsoWhenTheStoreDatabaseIsNotAvailable() {
        RentalHandler h = new Setup().handler();
        h.makeNewRental();
        assertEquals(CustomerResult.Status.NOT_FOUND, h.enterCustomerID("C-404").status());
    }

    // TC-UC3-34: 5a: a customer with an overdue rental cannot rent
    @Test
    void customerWithAnOverdueRentalCannotStartANewOne() {
        Setup s = new Setup();
        s.localCustomers.put("C-1", new Customer("C-1"));
        Rental old = new Rental("R01-000000", TODAY.minusDays(5));
        old.addLine(drill("S0", ItemStatus.RENTED));
        old.setPeriod(1, 1);
        s.localOpenRentals.add(old);
        RentalHandler h = s.handler();
        h.makeNewRental();
        assertEquals(CustomerResult.Status.OVERDUE, h.enterCustomerID("C-1").status());
    }

    // TC-UC3-35: A customer with an open rental that is not overdue can rent
    @Test
    void openRentalThatIsNotOverdueIsAccepted() {
        Setup s = new Setup();
        s.localCustomers.put("C-1", new Customer("C-1"));
        Rental open = new Rental("R01-000000", TODAY);
        open.addLine(drill("S0", ItemStatus.RENTED));
        open.setPeriod(1, 3);
        s.localOpenRentals.add(open);
        RentalHandler h = s.handler();
        h.makeNewRental();
        assertEquals(CustomerResult.Status.FOUND, h.enterCustomerID("C-1").status());
    }

    // TC-UC3-36: 4a.3: a new customer gets the next customer ID
    @Test
    void registerCustomerGivesTheNextCustomerID() {
        RentalHandler h = new Setup().handler();
        h.makeNewRental();
        assertEquals("R01-000007", h.registerCustomer());
    }

    // TC-UC3-37: An available item is added with description, fee per day and deposit, and held
    @Test
    void availableItemIsAddedAndHeld() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        RentalHandler h = s.handler();
        h.makeNewRental();
        RentalLineResult r = h.enterRentalItem("S1");
        assertEquals(RentalLineResult.Status.ADDED, r.status());
        assertEquals(1, r.lineNumber());
        assertEquals("Drill", r.description());
        assertEquals(Money.ofCents(500), r.feePerDay());
        assertEquals(Money.ofCents(2000), r.deposit());
        assertEquals(List.of("S1"), s.holds);
    }

    // TC-UC3-38: The same item twice is refused without a second hold
    @Test
    void sameItemTwiceIsRefusedWithoutASecondHold() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        assertEquals(RentalLineResult.Status.ALREADY_IN_RENTAL, h.enterRentalItem("S1").status());
        assertEquals(1, s.holds.size());
    }

    // TC-UC3-39: Unknown serial number: nothing is added
    @Test
    void unknownSerialNumberIsRefused() {
        RentalHandler h = new Setup().handler();
        h.makeNewRental();
        assertEquals(RentalLineResult.Status.UNKNOWN_ITEM, h.enterRentalItem("nope").status());
    }

    // TC-UC3-40: An item Rented or Under maintenance is refused with its status
    @Test
    void itemThatIsRentedOrUnderMaintenanceIsRefusedWithItsStatus() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.RENTED));
        s.itemsBySerial.put("S2", drill("S2", ItemStatus.UNDER_MAINTENANCE));
        RentalHandler h = s.handler();
        h.makeNewRental();
        RentalLineResult r1 = h.enterRentalItem("S1");
        RentalLineResult r2 = h.enterRentalItem("S2");
        assertEquals(RentalLineResult.Status.ITEM_NOT_AVAILABLE, r1.status());
        assertEquals(ItemStatus.RENTED, r1.itemStatus());
        assertEquals(ItemStatus.UNDER_MAINTENANCE, r2.itemStatus());
        assertTrue(s.holds.isEmpty());
    }

    // TC-UC3-41: An item held at another register is refused
    @Test
    void itemHeldAtAnotherRegisterIsRefused() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        s.holdAnswer = HoldResult.HELD_BY_OTHER;
        RentalHandler h = s.handler();
        h.makeNewRental();
        assertEquals(RentalLineResult.Status.ITEM_NOT_AVAILABLE, h.enterRentalItem("S1").status());
    }

    // TC-UC3-42: Store database down: rent from the local copy and keep a local hold
    @Test
    void storeDatabaseDownRentsFromTheLocalCopyAndKeepsALocalHold() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        s.holdAnswer = HoldResult.NOT_AVAILABLE;
        RentalHandler h = s.handler();
        h.makeNewRental();
        assertTrue(h.enterRentalItem("S1").isOk());
        assertEquals(List.of("S1"), s.localHolds);
    }

    // TC-UC3-43: The period gives fee, due date and deposit of the line
    @Test
    void periodOfOneThreeOrSevenDaysGivesFeeDueDateAndDeposit() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        RentalLineResult r = h.selectRentalPeriod(1, 3);
        assertEquals(RentalLineResult.Status.PERIOD_SET, r.status());
        assertEquals(Money.ofCents(1500), r.rentalFee());
        assertEquals(TODAY.plusDays(3), r.dueDate());
        assertEquals(Money.ofCents(2000), r.deposit());
    }

    // TC-UC3-44: Another period or a wrong line is refused; 8a: a new period can be chosen
    @Test
    void otherPeriodIsRefusedAndAnotherPeriodCanBeChosenAfterwards() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        assertEquals(RentalLineResult.Status.INVALID_PERIOD, h.selectRentalPeriod(1, 5).status());
        assertEquals(RentalLineResult.Status.INVALID_PERIOD, h.selectRentalPeriod(2, 1).status());
        assertEquals(Money.ofCents(3500), h.selectRentalPeriod(1, 7).rentalFee());
    }

    // TC-UC3-45: End: tax of the Tax Calculator on the fee, total = fee + tax + deposit
    @Test
    void endRentalUsesTheTaxOfTheCalculatorOnTheFeeAndNotOnTheDeposit() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        s.taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(150))));
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        h.selectRentalPeriod(1, 3);
        RentalTotals t = h.endRental();
        assertEquals(Money.ofCents(1500), t.fee());
        assertEquals(Money.ofCents(150), t.tax());
        assertEquals(Money.ofCents(2000), t.deposit());
        assertEquals(Money.ofCents(3650), t.total());
        assertFalse(t.taxToBeCorrected());
        assertEquals(TaxRequest.Type.RENTAL, s.lastTaxRequest.type());
        assertEquals(Money.ofCents(1500), s.lastTaxRequest.lines().get(0).subtotal());
    }

    // TC-UC3-46: Tax Calculator not available: default rate and the mark tax to be corrected
    @Test
    void endRentalUsesTheDefaultTaxRateWhenTheCalculatorIsNotAvailable() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        s.taxAnswer = TaxResult.notAvailable();
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        h.selectRentalPeriod(1, 3);
        RentalTotals t = h.endRental();
        assertEquals(Money.ofCents(150), t.tax());
        assertEquals(Money.ofCents(3650), t.total());
        assertTrue(t.taxToBeCorrected());
    }

    // TC-UC3-47: End refused while a line has no period
    @Test
    void endRentalNeedsAPeriodForEveryLine() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        s.taxAnswer = TaxResult.ok(List.of());
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        assertThrows(IllegalStateException.class, h::endRental);
    }

    // TC-UC3-48: Main success scenario until the end: known customer, two items with 1 and 3 days, totals
    @Test
    void mainSuccessScenarioOfUC3() {
        Setup s = new Setup();
        s.localCustomers.put("C-1", new Customer("C-1"));
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        s.itemsBySerial.put("S2", drill("S2", ItemStatus.AVAILABLE));
        s.taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(50)),
                new LineTax(2, Money.ofCents(150))));
        RentalHandler h = s.handler();

        assertEquals("R01-000001", h.makeNewRental());
        assertEquals(CustomerResult.Status.FOUND, h.enterCustomerID("C-1").status());
        assertTrue(h.enterRentalItem("S1").isOk());
        assertTrue(h.selectRentalPeriod(1, 1).isOk());
        assertTrue(h.enterRentalItem("S2").isOk());
        assertTrue(h.selectRentalPeriod(2, 3).isOk());
        RentalTotals t = h.endRental();

        assertEquals(Money.ofCents(2000), t.fee());
        assertEquals(Money.ofCents(200), t.tax());
        assertEquals(Money.ofCents(4000), t.deposit());
        assertEquals(Money.ofCents(6200), t.total());
    }

    // TC-UC3-49: Cancel: the holds are removed, the item stays Available, the rental is dropped
    @Test
    void cancelRentalRemovesTheHoldsAndDropsTheRental() {
        Setup s = new Setup();
        s.itemsBySerial.put("S1", drill("S1", ItemStatus.AVAILABLE));
        RentalHandler h = s.handler();
        h.makeNewRental();
        h.enterRentalItem("S1");
        h.cancelRental();
        assertEquals(List.of("S1"), s.removedHolds);
        assertEquals(List.of("S1"), s.removedLocalHolds);
        assertEquals(ItemStatus.AVAILABLE, s.itemsBySerial.get("S1").status());
        assertThrows(IllegalStateException.class, () -> h.enterRentalItem("S1"));
    }
}
