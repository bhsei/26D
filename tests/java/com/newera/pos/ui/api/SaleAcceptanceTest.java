package com.newera.pos.ui.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.CashPaymentMethod;
import com.newera.pos.application.CreditCardPaymentMethod;
import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.PaymentMethods;
import com.newera.pos.application.SaleHandler;
import com.newera.pos.application.interfaces.CardToken;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.technical.devices.CardReaderDriver;
import com.newera.pos.technical.devices.ReceiptPrinterDriver;
import com.newera.pos.technical.external.PaymentServiceAdapter;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.external.stub.PaymentServiceStub;
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import com.newera.pos.technical.logging.EventLog;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteEmployeeList;
import com.newera.pos.technical.storage.SqliteItemRepository;
import com.newera.pos.technical.storage.SqliteSettingsRepository;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Acceptance run of SRS §4.1 (AC-01 to AC-05, test plan §5.6) on the whole POS through the system API: the routes of
 * SaleController, the real SaleHandler, the local database (SQLite in memory with the test data: P-1001 Tent 89.99, stock 4;
 * P-1002 Camping stove 34.50, stock 10), the Tax Calculator stub (8.25 % per line), the real cash and card payment methods
 * with the simulated card reader and printer, and the Payment Service stub behind its adapter (DC-01). Every case checks
 * what the cashier sees in the answers and what the POS saved, printed and took from the stock.
 */
class SaleAcceptanceTest {

    SqliteDatabase db;
    ApiTestServer server;
    ReceiptPrinterDriver printer;
    CardReaderDriver cardReader;
    PaymentServiceStub paymentService;
    SqliteTransactionRepository transactions;
    final List<String> failedCalls = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.systemUTC();
        db = SqliteDatabase.inMemory();
        db.createSchema();
        db.runScript("/db/test_data_local.sql");
        CashierSession session = new CashierSession("R01-S0001", new Employee("E-100", "Test Cashier",
                EmployeeRole.CASHIER, true), clock.instant(), Money.ofCents(20000));
        transactions = new SqliteTransactionRepository(db, "R01");
        printer = new ReceiptPrinterDriver();
        cardReader = new CardReaderDriver();
        paymentService = new PaymentServiceStub();
        EventLog log = new EventLog() {
            @Override
            public synchronized void logFailedAttempt(String system, Instant time, String error) {
                failedCalls.add(system + ": " + error);
            }
        };
        // a short timeout instead of the 10 s of PaymentServiceAdapter.TIMEOUT, so that AC-05 does not wait 10 s
        PaymentServiceAdapter payments = new PaymentServiceAdapter(paymentService, log, Duration.ofMillis(300));
        PaymentMethods methods = new PaymentMethods(List.of(
                new CashPaymentMethod((reason, employeeID) -> DrawerStatus.OPENED, () -> "E-100", clock),
                new CreditCardPaymentMethod(cardReader, payments, transactions, "R01", clock)));
        ManagerApproval approval = new ManagerApproval(new HRSystemStub(), new SqliteEmployeeList(db, "R01"),
                new Store("NewEra"));
        SaleHandler sales = new SaleHandler(session, transactions, new ProductCatalog(new SqliteItemRepository(db)),
                new TaxCalculatorStub(), new SqliteSettingsRepository(db), methods, printer, approval);
        server = new ApiTestServer(app -> new SaleController(() -> sales).addRoutes(app));
    }

    @AfterEach
    void tearDown() {
        server.close();
        db.close();
    }

    /** Steps 1 to 4 of AC-01: P-1001 x 1 and P-1002 x 2, end of the sale; subtotal 158.99, tax 13.11, total 172.10. */
    String endedSale() {
        String sale = "/api/sales/" + server.send("POST", "/api/sales", null).text("saleID");
        ApiTestServer.Answer tent = server.send("POST", sale + "/lines", "{\"itemID\": \"P-1001\", \"quantity\": 1}");
        assertEquals("Tent 2 persons", tent.text("description"));
        assertEquals("89.99", tent.text("subtotal"));
        ApiTestServer.Answer stoves = server.send("POST", sale + "/lines", "{\"itemID\": \"P-1002\", \"quantity\": 2}");
        assertEquals("69.00", stoves.text("lineSubtotal"));
        assertEquals("158.99", stoves.text("subtotal"));
        ApiTestServer.Answer totals = server.send("POST", sale + "/end", null);
        assertEquals("13.11", totals.text("tax"));          // 7.42 + 5.69, tax per line
        assertEquals("172.10", totals.text("total"));
        return sale;
    }

    ApiTestServer.Answer pay(String sale, String tender, String amount) {
        return server.send("POST", sale + "/payment", "{\"tenderType\": \"" + tender + "\", \"amount\": \"" + amount + "\"}");
    }

    boolean saved(String sale) {
        return transactions.find(sale.substring(sale.lastIndexOf('/') + 1)).isPresent();
    }

    int stock(String itemID) {
        return new SqliteItemRepository(db).findProduct(itemID).orElseThrow().getStockLevel();
    }

    // AC-01: normal sale paid by credit card and approved: saved, stock reduced, receipt with only the last 4 digits
    @Test
    void ac01_normalSaleWithACardApproved() {
        String sale = endedSale();
        ApiTestServer.Answer paid = pay(sale, "CREDIT_CARD", "172.10");
        assertEquals(200, paid.status());
        assertEquals("APPROVED", paid.text("result"));
        assertEquals("4242", paid.text("last4"));
        assertFalse(paid.text("authorizationCode").isBlank());

        assertTrue(saved(sale));
        assertEquals(3, stock("P-1001"));
        assertEquals(8, stock("P-1002"));
        Receipt receipt = printer.printedReceipts().get(0);
        assertEquals(TenderType.CREDIT_CARD, receipt.getTender());
        assertEquals(Money.ofCents(17210), receipt.getTotal());
        assertEquals("4242", receipt.getLast4());
    }

    // AC-02: an item that is not in the catalog is rejected, no line is added and the sale goes on
    @Test
    void ac02_invalidItemIdentifier() {
        String sale = "/api/sales/" + server.send("POST", "/api/sales", null).text("saleID");
        server.send("POST", sale + "/lines", "{\"itemID\": \"P-1001\", \"quantity\": 1}");
        ApiTestServer.Answer unknown = server.send("POST", sale + "/lines", "{\"itemID\": \"P-9999\", \"quantity\": 1}");
        assertEquals(404, unknown.status());
        assertEquals("UNKNOWN_ITEM", unknown.text("error"));
        assertEquals("Unknown item P-9999", unknown.text("message"));

        ApiTestServer.Answer stove = server.send("POST", sale + "/lines", "{\"itemID\": \"P-1002\", \"quantity\": 1}");
        assertEquals(2, stove.json().path("lineNumber").asInt());
        assertEquals("124.49", stove.text("subtotal"));
        server.send("POST", sale + "/end", null);
        assertEquals("APPROVED", pay(sale, "CASH", "200.00").text("result"));
    }

    // AC-03: cash lower than the total is refused and nothing is saved; cash with change completes the sale
    @Test
    void ac03_cashPaymentWithChange() {
        String sale = endedSale();
        ApiTestServer.Answer tooLittle = pay(sale, "CASH", "100.00");
        assertEquals(422, tooLittle.status());
        assertEquals("WRONG_AMOUNT", tooLittle.text("error"));
        assertFalse(saved(sale));

        ApiTestServer.Answer paid = pay(sale, "CASH", "200.00");
        assertEquals("APPROVED", paid.text("result"));
        assertEquals("27.90", paid.text("changeDue"));
        assertEquals("OPENED", paid.text("drawerStatus"));
        assertTrue(saved(sale));
        Receipt receipt = printer.printedReceipts().get(0);
        assertEquals(Money.ofCents(20000), receipt.getAmountTendered());
        assertEquals(Money.ofCents(2790), receipt.getChangeDue());
    }

    // AC-04: a declined card keeps the sale open (nothing saved, stock unchanged, no receipt); cash then completes it
    @Test
    void ac04_creditCardDeclined() {
        String sale = endedSale();
        cardReader.presentCard(new CardToken(PaymentServiceStub.DECLINE_TOKEN + "-0001", "0001", YearMonth.of(2029, 12)));
        ApiTestServer.Answer declined = pay(sale, "CREDIT_CARD", "172.10");
        assertEquals(200, declined.status());
        assertEquals("DECLINED", declined.text("result"));
        assertEquals("insufficient funds", declined.text("reason"));
        assertFalse(saved(sale));
        assertEquals(4, stock("P-1001"));
        assertEquals(10, stock("P-1002"));
        assertTrue(printer.printedReceipts().isEmpty());

        ApiTestServer.Answer cash = pay(sale, "CASH", "200.00");
        assertEquals("APPROVED", cash.text("result"));
        assertEquals("27.90", cash.text("changeDue"));
        assertTrue(saved(sale));
    }

    // AC-05 (retry): the Payment Service does not answer in time: NOT_AVAILABLE, the failed call is logged without card
    // data and nothing is saved; the retry with the same transaction ID is approved once (one authorization only)
    @Test
    void ac05_paymentServiceNotAvailableThenRetry() {
        String sale = endedSale();
        paymentService.setDelay(Duration.ofSeconds(2));
        ApiTestServer.Answer noAnswer = pay(sale, "CREDIT_CARD", "172.10");
        assertEquals(200, noAnswer.status());
        assertEquals("NOT_AVAILABLE", noAnswer.text("result"));
        assertFalse(saved(sale));
        assertEquals(1, failedCalls.size());
        assertTrue(failedCalls.get(0).startsWith("Payment Service"));
        assertFalse(failedCalls.get(0).contains("tok-demo"));

        paymentService.setDelay(Duration.ZERO);
        ApiTestServer.Answer retry = pay(sale, "CREDIT_CARD", "172.10");
        assertEquals("APPROVED", retry.text("result"));
        assertEquals("AUTH000001", retry.text("authorizationCode"));
        assertTrue(saved(sale));
    }

    // AC-05 (cash instead): after the card got no answer the cashier takes cash; the sale is completed in cash
    @Test
    void ac05_paymentServiceNotAvailableThenCash() {
        String sale = endedSale();
        paymentService.setDelay(Duration.ofSeconds(2));
        assertEquals("NOT_AVAILABLE", pay(sale, "CREDIT_CARD", "172.10").text("result"));
        paymentService.setDelay(Duration.ZERO);

        ApiTestServer.Answer cash = pay(sale, "CASH", "200.00");
        assertEquals("APPROVED", cash.text("result"));
        assertEquals("27.90", cash.text("changeDue"));
        assertTrue(saved(sale));
        assertEquals(TenderType.CASH, printer.printedReceipts().get(0).getTender());
    }
}
