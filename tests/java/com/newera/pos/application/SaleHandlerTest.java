package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.CardReadResult;
import com.newera.pos.application.interfaces.CardToken;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.HRSystem;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.domain.transactions.Transaction;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of SaleHandler (UC1, contracts 1 to 4 and 31 to 33). The storage, the external systems and the devices
 * are fakes (DC-01): a fake answers the methods named in its map and fails on any other call.
 */
class SaleHandlerTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);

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

    // what the fakes received
    final List<Transaction> saved = new ArrayList<>();
    final List<AccountingRecord> records = new ArrayList<>();
    final List<Receipt> printed = new ArrayList<>();
    final List<String> voided = new ArrayList<>();
    final List<PaymentResult> paymentAnswers = new ArrayList<>();
    TaxResult taxAnswer;
    PrinterStatus printerStatus = PrinterStatus.READY;

    ProductDescription hammer;
    CashierSession session;
    SaleHandler handler;

    @BeforeEach
    void setUp() {
        hammer = new ProductDescription("P-HAMMER", "Hammer", Money.ofCents(1250), 1, 2, false, null, null);
        Map<String, ProductDescription> products = new HashMap<>();
        products.put("P-HAMMER", hammer);
        int[] next = {153};
        TransactionRepository transactions = fake(TransactionRepository.class, Map.of(
                "nextTransactionID", args -> "R02-000" + next[0]++,
                "saveOpenAuthorization", args -> null,
                "saveCompleted", args -> {
                    saved.add((Transaction) args[0]);
                    records.add((AccountingRecord) args[1]);
                    return null;
                }));
        ItemRepository items = fake(ItemRepository.class, Map.of(
                "findProduct", args -> Optional.ofNullable(products.get((String) args[0]))));
        TaxCalculator tax = fake(TaxCalculator.class, Map.of("calculateTax", args -> taxAnswer));
        SettingsRepository settings = fake(SettingsRepository.class, Map.of(
                "current", args -> new Settings(new BigDecimal("0.10"))));
        PaymentMethodsTest.FakePaymentService service = new PaymentMethodsTest.FakePaymentService() {
            @Override
            public PaymentResult authorize(com.newera.pos.application.interfaces.PaymentRequest request) {
                return paymentAnswers.remove(0);
            }

            @Override
            public PaymentResult voidAuthorization(String transactionID) {
                SaleHandlerTest.this.voided.add(transactionID);
                return PaymentResult.approved(null, null, null);
            }
        };
        PaymentMethods methods = new PaymentMethods(List.of(
                new CashPaymentMethod((reason, employeeID) -> DrawerStatus.OPENED, () -> "C7", CLOCK),
                new CreditCardPaymentMethod(() -> CardReadResult.ok(new CardToken("tok", "4242", null)), service,
                        transactions, "R02", CLOCK)));
        HRSystem hr = fake(HRSystem.class, Map.of("checkEmployee", args -> "1234".equals(args[1])
                ? EmployeeCheck.valid("M1", "Maria", EmployeeRole.STORE_MANAGER)
                : EmployeeCheck.invalid((String) args[0])));
        ManagerApproval approval = new ManagerApproval(hr, fake(EmployeeList.class, Map.of()), new Store("NewEra"));
        session = new CashierSession("S1", new Employee("C7", "Carlos", EmployeeRole.CASHIER, true),
                CLOCK.instant(), Money.ofCents(10000));
        handler = new SaleHandler(session, transactions, new ProductCatalog(items), tax, settings, methods,
                receipt -> {
                    printed.add(receipt);
                    return printerStatus;
                }, approval);
    }

    // TC-UC1-15: main success scenario with cash: new sale, item, end, payment, saved and printed (AC-01, FR-01 to FR-16)
    @Test
    void mainSuccessScenarioWithCash() {
        String id = handler.makeNewSale();
        assertEquals("R02-000153", id);
        assertTrue(session.hasOpenTransaction());

        LineResult line = handler.enterItem("P-HAMMER", 1);
        assertEquals(LineResult.Status.ADDED, line.status());
        assertEquals(1, line.lineNumber());
        assertEquals("Hammer", line.description());
        assertEquals(Money.ofCents(1250), line.subtotal());
        assertFalse(line.stockBelowZero());

        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(125))));
        TotalResult total = handler.endSale();
        assertEquals(TotalResult.Status.OK, total.status());
        assertEquals(Money.ofCents(1375), total.total());
        assertFalse(total.taxToBeCorrected());

        PaymentOutcome outcome = handler.makePayment(Money.ofCents(2000), TenderType.CASH);
        assertTrue(outcome.isApproved());
        assertEquals(Money.ofCents(625), outcome.changeDue());
        assertEquals(id, outcome.receiptNumber());
        assertEquals(PrinterStatus.READY, outcome.printerStatus());

        assertEquals(1, saved.size());
        assertEquals(id, records.get(0).getTransactionID());
        assertEquals(1, printed.size());
        assertEquals(0, hammer.getStockLevel());
        assertTrue(handler.currentSale().isEmpty());
        assertFalse(session.hasOpenTransaction());
        assertEquals(Money.ofCents(10000 + 1375), session.expectedCash());
    }

    // TC-UC1-16: card payment approved, last 4 digits and authorization code (FR-11, FR-71)
    @Test
    void cardPayment() {
        handler.makeNewSale();
        handler.enterItem("P-HAMMER", 1);
        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(125))));
        handler.endSale();
        paymentAnswers.add(PaymentResult.approved("A77", "REF77", "4242"));
        PaymentOutcome outcome = handler.makePayment(Money.ofCents(1375), TenderType.CREDIT_CARD);
        assertTrue(outcome.isApproved());
        assertEquals("4242", outcome.last4());
        assertEquals("4242", printed.get(0).getLast4());
        assertEquals("A77", records.get(0).getAuthorizationCode());
    }

    // TC-UC1-17: 4a unknown item: nothing is added (404)
    @Test
    void unknownItem() {
        handler.makeNewSale();
        assertEquals(LineResult.Status.UNKNOWN_ITEM, handler.enterItem("P-NONE", 1).status());
        assertFalse(handler.currentSale().get().hasLines());
        assertThrows(IllegalArgumentException.class, () -> handler.enterItem("P-HAMMER", 0));
    }

    // TC-UC1-18: 11c the stock level falls below zero: warning, the sale goes on (FR-19)
    @Test
    void stockBelowZero() {
        handler.makeNewSale();
        assertTrue(handler.enterItem("P-HAMMER", 2).stockBelowZero());
    }

    // TC-UC1-19: 6a end without lines (409); 7a Tax Calculator not available: default rate and the mark (IR-05)
    @Test
    void endSaleExtensions() {
        handler.makeNewSale();
        assertEquals(TotalResult.Status.NO_LINES, handler.endSale().status());
        handler.enterItem("P-HAMMER", 1);
        taxAnswer = TaxResult.notAvailable();
        TotalResult total = handler.endSale();
        assertEquals(Money.ofCents(125), total.tax());
        assertTrue(total.taxToBeCorrected());
    }

    // TC-UC1-20: payment refused: sale not ended (409), cash lower than the total (422); nothing is saved
    @Test
    void paymentRefused() {
        handler.makeNewSale();
        handler.enterItem("P-HAMMER", 1);
        assertEquals(PayCheck.NOT_COMPLETE, handler.makePayment(Money.ofCents(5000), TenderType.CASH).check());
        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(125))));
        handler.endSale();
        PaymentOutcome outcome = handler.makePayment(Money.ofCents(1000), TenderType.CASH);
        assertEquals(PaymentOutcome.Status.REFUSED, outcome.status());
        assertEquals(PayCheck.WRONG_AMOUNT, outcome.check());
        assertTrue(saved.isEmpty());
    }

    // TC-UC1-21: 9b2b card not available, then cash: the card authorization is voided first (AD-07, IR-15)
    @Test
    void cardNotAvailableThenCash() {
        String id = handler.makeNewSale();
        handler.enterItem("P-HAMMER", 1);
        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(125))));
        handler.endSale();
        paymentAnswers.add(PaymentResult.notAvailable("timeout"));
        assertEquals(PaymentOutcome.Status.NOT_AVAILABLE,
                handler.makePayment(Money.ofCents(1375), TenderType.CREDIT_CARD).status());
        assertTrue(saved.isEmpty());
        assertTrue(handler.makePayment(Money.ofCents(1375), TenderType.CASH).isApproved());
        assertEquals(List.of(id), voided);
    }

    // TC-UC1-22: remove a line (Contract 32) and price approved by a store manager (Contract 31, BR-04)
    @Test
    void removeItemAndOverridePrice() {
        handler.makeNewSale();
        handler.enterItem("P-HAMMER", 1);
        handler.enterItem("P-HAMMER", 2);
        assertEquals(Money.ofCents(2500), handler.removeItem(1));

        assertEquals(LineResult.Status.NOT_APPROVED,
                handler.overridePrice(2, Money.ofCents(1000), "M1", "0000").status());
        LineResult changed = handler.overridePrice(2, Money.ofCents(1000), "M1", "1234");
        assertEquals(LineResult.Status.PRICE_CHANGED, changed.status());
        assertEquals(Money.ofCents(2000), changed.subtotal());
        Sale sale = handler.currentSale().get();
        assertEquals("M1", sale.line(2).get().getPriceApprovedBy().getEmployeeID());
        assertThrows(IllegalArgumentException.class, () -> handler.overridePrice(9, Money.ofCents(1), "M1", "1234"));
    }

    // TC-UC1-23: cancel a sale that is not paid: no stock change, nothing saved (Contract 33)
    @Test
    void cancelSale() {
        handler.makeNewSale();
        handler.enterItem("P-HAMMER", 1);
        handler.cancelSale();
        assertTrue(handler.currentSale().isEmpty());
        assertFalse(session.hasOpenTransaction());
        assertEquals(1, hammer.getStockLevel());
        assertTrue(saved.isEmpty());
        assertThrows(IllegalStateException.class, () -> handler.cancelSale());
    }

    // IR-13: printer without paper: the sale is saved anyway and the receipt can be reprinted
    @Test
    void printerWithoutPaper() {
        printerStatus = PrinterStatus.NO_PAPER;
        handler.makeNewSale();
        handler.enterItem("P-HAMMER", 1);
        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(125))));
        handler.endSale();
        PaymentOutcome outcome = handler.makePayment(Money.ofCents(1375), TenderType.CASH);
        assertTrue(outcome.isApproved());
        assertEquals(PrinterStatus.NO_PAPER, outcome.printerStatus());
        assertEquals(1, saved.size());
    }

    // TC-UC1-24: one sale at a time: a sale left without paying it (back from S-04) is cancelled by the next one (D-9)
    @Test
    void oneSaleAtATime() {
        handler.makeNewSale();
        handler.enterItem("P-HAMMER", 1);
        handler.makeNewSale();
        assertEquals(1, session.getTransactions().size());
        assertTrue(handler.currentSale().get().lines().isEmpty());
        assertEquals(1, hammer.getStockLevel());
        assertSame(handler.currentSale().get(), session.getTransactions().get(0));
        assertNull(handler.currentSale().get().getPayment());

        // the card of the sale that was left got no answer: its authorization is voided, as in cancelSale (IR-15)
        String left = handler.currentSale().get().transactionID();
        handler.enterItem("P-HAMMER", 1);
        taxAnswer = TaxResult.ok(List.of(new LineTax(1, Money.ofCents(125))));
        handler.endSale();
        paymentAnswers.add(PaymentResult.notAvailable("timeout"));
        assertEquals(PaymentOutcome.Status.NOT_AVAILABLE,
                handler.makePayment(Money.ofCents(1375), TenderType.CREDIT_CARD).status());
        assertTrue(voided.isEmpty());
        handler.makeNewSale();
        assertEquals(List.of(left), voided);
        assertEquals(1, session.getTransactions().size());
        assertTrue(saved.isEmpty());
    }
}
