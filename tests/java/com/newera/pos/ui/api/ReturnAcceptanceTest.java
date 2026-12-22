package com.newera.pos.ui.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.newera.pos.application.CashPaymentMethod;
import com.newera.pos.application.CreditCardPaymentMethod;
import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.PaymentMethods;
import com.newera.pos.application.ReturnHandler;
import com.newera.pos.application.SaleHandler;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.QuantitiesResult;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TransactionResult;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.technical.devices.CardReaderDriver;
import com.newera.pos.technical.devices.ReceiptPrinterDriver;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.external.stub.PaymentServiceStub;
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteEmployeeList;
import com.newera.pos.technical.storage.SqliteItemRepository;
import com.newera.pos.technical.storage.SqliteSettingsRepository;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Acceptance test of UC2 Process Return through the system API (TC-UC2-51): a sale is made with the routes of
 * SaleController and returned with the routes of ReturnController, on the same open session, the same local database
 * (SQLite in memory with the test data) and the simulators of the project: the real CashPaymentMethod and
 * CreditCardPaymentMethod, the card reader, the printer and the Payment Service stub (DC-01). Only the store database
 * is a fake. The clock is the system clock: the sale is a few seconds old, inside the refund period of 30 days (BR-07).
 */
class ReturnAcceptanceTest {

    SqliteDatabase db;
    ApiTestServer server;
    ReceiptPrinterDriver printer;
    PaymentServiceStub paymentService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.systemUTC();
        db = SqliteDatabase.inMemory();
        db.createSchema();
        db.runScript("/db/test_data_local.sql");
        CashierSession session = new CashierSession("R01-S0001", new Employee("E-100", "Test Cashier",
                EmployeeRole.CASHIER, true), clock.instant(), Money.ofCents(20000));
        SqliteTransactionRepository transactions = new SqliteTransactionRepository(db, "R01");
        printer = new ReceiptPrinterDriver();
        paymentService = new PaymentServiceStub();
        PaymentMethods methods = new PaymentMethods(List.of(
                new CashPaymentMethod((reason, employeeID) -> DrawerStatus.OPENED, () -> "E-100", clock),
                new CreditCardPaymentMethod(new CardReaderDriver(), paymentService, transactions, "R01", clock)));
        ManagerApproval approval = new ManagerApproval(new HRSystemStub(), new SqliteEmployeeList(db, "R01"),
                new Store("NewEra"));
        SaleHandler sales = new SaleHandler(session, transactions, new ProductCatalog(new SqliteItemRepository(db)),
                new TaxCalculatorStub(), new SqliteSettingsRepository(db), methods, printer, approval);
        ReturnHandler returns = new ReturnHandler(session, transactions, storeSync(), clock, methods, printer, approval,
                paymentService);
        server = new ApiTestServer(app -> {
            new SaleController(() -> sales).addRoutes(app);
            new ReturnController(() -> returns).addRoutes(app);
        });
    }

    /** The store database knows no other sale and no return of another register. */
    StoreDatabaseSync storeSync() {
        return (StoreDatabaseSync) Proxy.newProxyInstance(StoreDatabaseSync.class.getClassLoader(),
                new Class<?>[] {StoreDatabaseSync.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "findTransaction" -> TransactionResult.notFound();
                    case "returnedQuantities" -> QuantitiesResult.found(Map.of());
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @AfterEach
    void tearDown() {
        server.close();
        db.close();
    }

    /** UC1 through the API: one tent P-1001 sold and paid with this tender; the answer has the receipt and the total. */
    record Sold(String receiptNumber, String total) { }

    Sold sellATent(String tender) {
        String sale = "/api/sales/" + server.send("POST", "/api/sales", null).text("saleID");
        assertEquals(200, server.send("POST", sale + "/lines", "{\"itemID\": \"P-1001\", \"quantity\": 1}").status());
        String total = server.send("POST", sale + "/end", null).text("total");
        String amount = tender.equals("CASH") ? "200.00" : total;
        ApiTestServer.Answer paid = server.send("POST", sale + "/payment",
                "{\"tenderType\": \"" + tender + "\", \"amount\": \"" + amount + "\"}");
        assertEquals(200, paid.status());
        assertEquals("APPROVED", paid.text("result"));
        assertFalse(paid.text("receiptNumber").isBlank());
        return new Sold(paid.text("receiptNumber"), total);
    }

    /** UC2 through the API: the tent of this sale is returned in a resellable condition; the answer of the confirmation. */
    String returnTheTent(String receiptNumber, String expectedTender) {
        String path = "/api/returns/" + server.send("POST", "/api/returns", null).text("returnID");
        ApiTestServer.Answer sale = server.send("PUT", path + "/sale", "{\"receiptNumber\": \"" + receiptNumber + "\"}");
        assertEquals(200, sale.status());
        assertEquals(expectedTender, sale.text("tender"));
        assertEquals(201, server.send("POST", path + "/lines",
                "{\"itemID\": \"P-1001\", \"quantity\": 1, \"condition\": \"RESELLABLE\"}").status());
        return path;
    }

    // TC-UC2-51 (1 of 2, cash): a sale paid in cash is returned; the refund is paid in cash, the receipt shows the
    // receipt number of the sale (FR-29) and the refund is the total of the sale
    @Test
    void returnOfASalePaidInCash() {
        Sold sold = sellATent("CASH");
        String path = returnTheTent(sold.receiptNumber(), "CASH");

        ApiTestServer.Answer confirmed = server.send("POST", path + "/confirm", null);
        assertEquals(200, confirmed.status());
        assertEquals("CASH_PAID", confirmed.text("refund"));
        assertFalse(confirmed.text("receiptNumber").isBlank());

        ApiTestServer.Answer refund = server.send("GET", path + "/refund", null);
        assertEquals(200, refund.status());
        assertEquals("CASH_PAID", refund.text("refund"));
        assertEquals("CASH", refund.text("tender"));
        assertEquals(sold.total(), refund.text("amount"));
        assertEquals(sold.receiptNumber(), lastReceipt().getOriginalReceiptNumber());
        assertEquals(confirmed.text("receiptNumber"), lastReceipt().getNumber());
    }

    // TC-UC2-51 (2 of 2, card): a sale paid by card is returned; the Payment Service stub approves the refund, which is
    // paid on the card; the receipt shows the receipt number of the sale (FR-29)
    @Test
    void returnOfASalePaidByCard() {
        Sold sold = sellATent("CREDIT_CARD");
        String path = returnTheTent(sold.receiptNumber(), "CREDIT_CARD");

        ApiTestServer.Answer confirmed = server.send("POST", path + "/confirm", null);
        assertEquals(200, confirmed.status());
        assertEquals("CARD_REFUNDED", confirmed.text("refund"));
        assertFalse(confirmed.text("receiptNumber").isBlank());

        ApiTestServer.Answer refund = server.send("GET", path + "/refund", null);
        assertEquals(200, refund.status());
        assertEquals("CARD_REFUNDED", refund.text("refund"));
        assertEquals("CREDIT_CARD", refund.text("tender"));
        assertEquals(sold.total(), refund.text("amount"));
        String returnID = path.substring(path.lastIndexOf('/') + 1);
        assertEquals(PaymentResult.Status.APPROVED, paymentService.refundStatus(returnID).status());
        assertEquals(sold.receiptNumber(), lastReceipt().getOriginalReceiptNumber());
        assertEquals(confirmed.text("receiptNumber"), lastReceipt().getNumber());
    }

    Receipt lastReceipt() {
        List<Receipt> printed = printer.printedReceipts();
        return printed.get(printed.size() - 1);
    }
}
