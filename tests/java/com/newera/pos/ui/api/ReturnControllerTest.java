package com.newera.pos.ui.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.newera.pos.application.CashPaymentMethod;
import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.PaymentMethods;
import com.newera.pos.application.ReturnHandler;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.QuantitiesResult;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TransactionResult;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import com.newera.pos.technical.devices.ReceiptPrinterDriver;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.external.stub.PaymentServiceStub;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteEmployeeList;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the routes of ReturnController (system_interfaces.md §3.3) with the real ReturnHandler and the local
 * database with the test data: the sale R01-000001 of 3 Dec 2026 (a tent P-1001 and a camping stove P-1002), paid in cash.
 * The store database is a fake (DC-01).
 */
class ReturnControllerTest {

    /** 8 Dec 2026: the sale is 5 days old, inside the refund period of 30 days (BR-07). */
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);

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
        ReturnHandler handler = new ReturnHandler(session, new SqliteTransactionRepository(db, "R01"), storeSync(),
                CLOCK, methods, new ReceiptPrinterDriver(), approval, new PaymentServiceStub());
        server = new ApiTestServer(app -> new ReturnController(() -> handler).addRoutes(app));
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

    // TC-API-30: UC2 main scenario through the system API: sale, wrong lines (409), a line removed and entered again,
    // confirm: the refund is paid in cash and the receipt number comes back
    @Test
    void returnRefundedInCash() {
        ApiTestServer.Answer created = server.send("POST", "/api/returns", null);
        assertEquals(201, created.status());
        String path = "/api/returns/" + created.text("returnID");

        assertEquals(409, server.send("POST", path + "/confirm", null).status());   // no line yet
        assertEquals(404, server.send("PUT", path + "/sale", "{\"receiptNumber\": \"R01-000099\"}").status());
        ApiTestServer.Answer sale = server.send("PUT", path + "/sale", "{\"receiptNumber\": \"R01-000001\"}");
        assertEquals(200, sale.status());
        assertEquals("CASH", sale.text("tender"));

        assertEquals("NOT_IN_SALE", server.send("POST", path + "/lines",
                "{\"itemID\": \"P-9999\", \"quantity\": 1, \"condition\": \"RESELLABLE\"}").text("error"));
        assertEquals("QUANTITY_TOO_LARGE", server.send("POST", path + "/lines",
                "{\"itemID\": \"P-1001\", \"quantity\": 5, \"condition\": \"RESELLABLE\"}").text("error"));
        assertEquals(400, server.send("POST", path + "/lines",
                "{\"itemID\": \"P-1001\", \"quantity\": 1, \"condition\": \"BROKEN\"}").status());

        ApiTestServer.Answer line = server.send("POST", path + "/lines",
                "{\"itemID\": \"P-1001\", \"quantity\": 1, \"condition\": \"RESELLABLE\"}");
        assertEquals(201, line.status());
        int lineNumber = line.json().path("lineNumber").asInt();
        ApiTestServer.Answer removed = server.send("DELETE", path + "/lines/" + lineNumber, null);
        assertEquals(200, removed.status());
        assertEquals("0.00", removed.text("refundTotal"));
        assertEquals(409, server.send("POST", path + "/confirm", null).status());   // no line: "Enter an item"
        assertEquals(201, server.send("POST", path + "/lines",
                "{\"itemID\": \"P-1001\", \"quantity\": 1, \"condition\": \"RESELLABLE\"}").status());

        ApiTestServer.Answer confirmed = server.send("POST", path + "/confirm", null);
        assertEquals(200, confirmed.status());
        assertEquals("CASH_PAID", confirmed.text("refund"));
        assertFalse(confirmed.text("receiptNumber").isBlank());
        ApiTestServer.Answer refund = server.send("GET", path + "/refund", null);   // pending refund mode (§3.8)
        assertEquals(200, refund.status());
        assertEquals("CASH_PAID", refund.text("refund"));
        assertEquals("CASH", refund.text("tender"));
        assertEquals(404, server.send("DELETE", path, null).status());   // no longer in progress
    }

    // TC-API-31: a return that is not confirmed is cancelled (204); an unknown return is 404
    @Test
    void cancelAndUnknownReturn() {
        String id = server.send("POST", "/api/returns", null).text("returnID");
        assertEquals(404, server.send("PUT", "/api/returns/R01-999999/sale", "{\"receiptNumber\": \"R01-000001\"}")
                .status());
        assertEquals(204, server.send("DELETE", "/api/returns/" + id, null).status());
        assertEquals(404, server.send("DELETE", "/api/returns/" + id, null).status());
    }

    // TC-API-32: the approval and the status of a return without a saved refund are conflicts (409); the reason is
    // required (400)
    @Test
    void approvalAndStatusOfAnotherReturn() {
        assertEquals(404, server.send("GET", "/api/returns/R01-000050/refund", null).status());
        assertEquals(409, server.send("POST", "/api/returns/R01-000050/refund-status", null).status());
        assertEquals(409, server.send("POST", "/api/returns/R01-000050/cash-approval",
                "{\"reason\": \"card closed\", \"manager\": {\"employeeID\": \"M1\", \"pin\": \"1234\"}}").status());
        assertEquals(400, server.send("POST", "/api/returns/R01-000050/cash-approval",
                "{\"manager\": {\"employeeID\": \"M1\", \"pin\": \"1234\"}}").status());
    }
}
