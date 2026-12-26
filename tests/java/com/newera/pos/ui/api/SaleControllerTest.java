package com.newera.pos.ui.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.CashPaymentMethod;
import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.PaymentMethods;
import com.newera.pos.application.SaleHandler;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import com.newera.pos.technical.devices.ReceiptPrinterDriver;
import com.newera.pos.technical.external.stub.HRSystemStub;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the routes of SaleController (system_interfaces.md §3.2) with the real SaleHandler, the local database
 * with the test data (SQLite in memory) and the stubs of the Tax Calculator and the HR System (DC-01).
 */
class SaleControllerTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC);

    SqliteDatabase db;
    ApiTestServer server;

    @BeforeEach
    void setUp() {
        db = SqliteDatabase.inMemory();
        db.createSchema();
        db.runScript("/db/test_data_local.sql");
        CashierSession session = new CashierSession("R01-S0001", new Employee("E-100", "Test Cashier",
                EmployeeRole.CASHIER, true), CLOCK.instant(), Money.ofCents(20000));
        PaymentMethods methods = new PaymentMethods(List.of(new CashPaymentMethod(
                (reason, employeeID) -> DrawerStatus.OPENED, () -> "E-100", CLOCK)));
        ManagerApproval approval = new ManagerApproval(new HRSystemStub(), new SqliteEmployeeList(db, "R01"),
                new Store("NewEra"));
        SaleHandler handler = new SaleHandler(session, new SqliteTransactionRepository(db, "R01"),
                new ProductCatalog(new SqliteItemRepository(db)), new TaxCalculatorStub(), new SqliteSettingsRepository(db),
                methods, new ReceiptPrinterDriver(), approval);
        server = new ApiTestServer(app -> new SaleController(() -> handler).addRoutes(app));
    }

    @AfterEach
    void tearDown() {
        server.close();
        db.close();
    }

    // TC-API-01: UC1 main success scenario through the system API: new sale, two items, end, cash payment
    @Test
    void saleWithCash() {
        ApiTestServer.Answer created = server.send("POST", "/api/sales", null);
        assertEquals(201, created.status());
        String sale = "/api/sales/" + created.text("saleID");

        ApiTestServer.Answer line = server.send("POST", sale + "/lines", "{\"itemID\": \"P-1002\", \"quantity\": 2}");
        assertEquals(200, line.status());
        assertEquals(1, line.json().path("lineNumber").asInt());
        assertEquals("Camping stove", line.text("description"));
        assertEquals("69.00", line.text("lineSubtotal"));
        server.send("POST", sale + "/lines", "{\"itemID\": \"P-1001\"}");

        ApiTestServer.Answer totals = server.send("POST", sale + "/end", null);
        assertEquals(200, totals.status());
        assertEquals("158.99", totals.text("subtotal"));
        assertEquals("13.11", totals.text("tax"));         // 5.69 + 7.42, tax per line
        assertEquals("172.10", totals.text("total"));

        assertEquals(422, server.send("POST", sale + "/payment",
                "{\"tenderType\": \"CASH\", \"amount\": \"100.00\"}").status());
        ApiTestServer.Answer paid = server.send("POST", sale + "/payment",
                "{\"tenderType\": \"CASH\", \"amount\": \"200.00\"}");
        assertEquals(200, paid.status());
        assertEquals("APPROVED", paid.text("result"));
        assertEquals("27.90", paid.text("changeDue"));
        assertFalse(paid.text("receiptNumber").isBlank());
        // the sale is not in progress any more
        assertEquals(404, server.send("POST", sale + "/end", null).status());
    }

    // TC-API-02: errors of the sale routes: 404 unknown item or sale, 400 invalid input (also an amount sent as a bare
    // number instead of a string, system_interfaces.md §2), 409 sale without lines
    @Test
    void errors() {
        String sale = "/api/sales/" + server.send("POST", "/api/sales", null).text("saleID");
        ApiTestServer.Answer unknown = server.send("POST", sale + "/lines", "{\"itemID\": \"P-9999\", \"quantity\": 1}");
        assertEquals(404, unknown.status());
        assertEquals("UNKNOWN_ITEM", unknown.text("error"));
        assertEquals(400, server.send("POST", sale + "/lines", "{\"itemID\": \"P-1002\", \"quantity\": 1.5}").status());
        assertEquals(400, server.send("POST", sale + "/lines", "{\"itemID\": \"P-1002\", \"quantity\": 0}").status());
        assertEquals(400, server.send("POST", sale + "/lines", "not json").status());
        assertEquals(400, server.send("POST", sale + "/payment", "{\"tenderType\": \"CASH\", \"amount\": 10000}").status());
        assertEquals(404, server.send("POST", "/api/sales/R01-999999/end", null).status());
        assertEquals("NO_LINES", server.send("POST", sale + "/end", null).text("error"));
        assertEquals(201, server.send("POST", "/api/sales", null).status());     // one sale at a time: the one that was left
        assertEquals(404, server.send("POST", sale + "/end", null).status());    // is cancelled (D-9)
    }

    // TC-API-03: price override needs a store manager (403); remove a line; cancel the sale (204)
    @Test
    void overrideRemoveAndCancel() {
        String sale = "/api/sales/" + server.send("POST", "/api/sales", null).text("saleID");
        server.send("POST", sale + "/lines", "{\"itemID\": \"P-1002\", \"quantity\": 1}");
        server.send("POST", sale + "/lines", "{\"itemID\": \"P-1001\", \"quantity\": 1}");
        assertEquals(403, server.send("PUT", sale + "/lines/1/price",
                "{\"newPrice\": \"30.00\", \"manager\": {\"employeeID\": \"E-200\", \"pin\": \"0000\"}}").status());
        assertEquals(403, server.send("PUT", sale + "/lines/1/price", "{\"newPrice\": \"30.00\"}").status());
        ApiTestServer.Answer changed = server.send("PUT", sale + "/lines/1/price",
                "{\"newPrice\": \"30.00\", \"manager\": {\"employeeID\": \"E-200\", \"pin\": \"9999\"}}");
        assertEquals(200, changed.status());
        assertEquals("PRICE_CHANGED", changed.text("status"));
        assertEquals("119.99", changed.text("subtotal"));
        assertFalse(changed.json().toString().contains("9999"));
        assertEquals("30.00", server.send("DELETE", sale + "/lines/2", null).text("subtotal"));
        assertEquals(204, server.send("DELETE", sale, null).status());
        assertEquals(201, server.send("POST", "/api/sales", null).status());
    }

    // TC-API-04: the tenders of the configuration
    @Test
    void tenders() {
        ApiTestServer.Answer tenders = server.send("GET", "/api/tenders", null);
        assertEquals(200, tenders.status());
        assertEquals("CASH", tenders.json().get(0).path("tender").asText());
        assertTrue(tenders.json().get(0).path("available").asBoolean());
    }
}
