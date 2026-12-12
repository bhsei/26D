package com.newera.pos.ui.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.CashPaymentMethod;
import com.newera.pos.application.PaymentMethods;
import com.newera.pos.application.RentalHandler;
import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.technical.devices.ReceiptPrinterDriver;
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteItemRepository;
import com.newera.pos.technical.storage.SqliteSettingsRepository;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the routes of RentalController (system_interfaces.md §3.4) with the real RentalHandler and the local
 * database with the test data: the kayaks KY-0001 (rented, due 6 Dec 2026, to R01-C000001) and KY-0002 (available),
 * fee 25.00 per day, deposit 100.00. The store database is a fake that holds every item (DC-01).
 */
class RentalControllerTest {

    /** 16 Dec 2026: the rental of R01-C000001 (KY-0001, due 6 Dec) is overdue. */
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC);

    SqliteDatabase db;
    ApiTestServer server;
    final List<String> removedHolds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        db = SqliteDatabase.inMemory();
        db.createSchema();
        db.runScript("/db/test_data_local.sql");
        CashierSession session = new CashierSession("R01-S0001", new Employee("E-100", "Test Cashier",
                EmployeeRole.CASHIER, true), CLOCK.instant(), Money.ofCents(20000));
        PaymentMethods methods = new PaymentMethods(List.of(new CashPaymentMethod(
                (reason, employeeID) -> DrawerStatus.OPENED, () -> "E-100", CLOCK)));
        RentalHandler handler = new RentalHandler(session, new SqliteTransactionRepository(db, "R01"),
                new SqliteItemRepository(db), storeSync(), new TaxCalculatorStub(), new SqliteSettingsRepository(db),
                methods, new ReceiptPrinterDriver(), CLOCK);
        server = new ApiTestServer(app -> new RentalController(() -> handler).addRoutes(app));
    }

    /** The store database holds every item for this register and knows no other customer or rental. */
    StoreDatabaseSync storeSync() {
        return (StoreDatabaseSync) Proxy.newProxyInstance(StoreDatabaseSync.class.getClassLoader(),
                new Class<?>[] {StoreDatabaseSync.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "putHold" -> HoldResult.HELD;
                    case "removeHold" -> {
                        removedHolds.add((String) args[0]);
                        yield null;
                    }
                    case "findCustomer" -> CustomerResult.notFound();
                    case "findOpenRentalsOfCustomer" -> RentalsResult.found(List.of());
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @AfterEach
    void tearDown() {
        server.close();
        db.close();
    }

    String newRental() {
        ApiTestServer.Answer created = server.send("POST", "/api/rentals", null);
        assertEquals(201, created.status());
        return "/api/rentals/" + created.text("rentalID");
    }

    // TC-API-20: a new rental (201), one rental at a time (409), unknown rental in the path (404)
    @Test
    void newRental_oneAtATime() {
        String rental = newRental();
        assertTrue(rental.startsWith("/api/rentals/R01-"));
        assertEquals(409, server.send("POST", "/api/rentals", null).status());
        ApiTestServer.Answer unknown = server.send("POST", "/api/rentals/R01-999999/customer", null);
        assertEquals(404, unknown.status());
        assertEquals("RENTAL_NOT_FOUND", unknown.text("error"));
    }

    // TC-API-21: UC3 step 4: unknown customer (404, 4a), overdue customer (409, BR-12), new customer (201, 4a.3)
    @Test
    void customer() {
        String rental = newRental();
        ApiTestServer.Answer unknown = server.send("PUT", rental + "/customer", "{\"customerID\": \"R01-C999999\"}");
        assertEquals(404, unknown.status());
        assertEquals("UNKNOWN_CUSTOMER", unknown.text("error"));
        ApiTestServer.Answer overdue = server.send("PUT", rental + "/customer", "{\"customerID\": \"R01-C000001\"}");
        assertEquals(409, overdue.status());
        assertEquals("OVERDUE_RENTAL", overdue.text("error"));
        assertEquals(400, server.send("PUT", rental + "/customer", "{}").status());
        ApiTestServer.Answer created = server.send("POST", rental + "/customer", null);
        assertEquals(201, created.status());
        assertTrue(created.text("customerID").startsWith("R01-C"));
    }

    // TC-API-22: UC3 steps 6 to 8: the available kayak is added, its period is set; 404, 409 and 400 answers
    @Test
    void itemAndPeriod() {
        String rental = newRental();
        server.send("POST", rental + "/customer", null);
        ApiTestServer.Answer unknown = server.send("POST", rental + "/lines", "{\"serialNumber\": \"KY-9999\"}");
        assertEquals(404, unknown.status());
        assertEquals("UNKNOWN_ITEM", unknown.text("error"));
        ApiTestServer.Answer rented = server.send("POST", rental + "/lines", "{\"serialNumber\": \"KY-0001\"}");
        assertEquals(409, rented.status());
        assertEquals("ITEM_NOT_AVAILABLE", rented.text("error"));

        ApiTestServer.Answer line = server.send("POST", rental + "/lines", "{\"serialNumber\": \"KY-0002\"}");
        assertEquals(200, line.status());
        assertEquals("ADDED", line.text("status"));
        assertEquals(1, line.json().path("lineNumber").asInt());
        assertEquals("Kayak (rental)", line.text("description"));
        assertEquals("25.00", line.text("feePerDay"));
        assertEquals("100.00", line.text("deposit"));
        assertEquals("ALREADY_IN_RENTAL", server.send("POST", rental + "/lines", "{\"serialNumber\": \"KY-0002\"}").text("error"));

        assertEquals(400, server.send("PUT", rental + "/lines/1/period", "{\"days\": 5}").status());
        assertEquals(400, server.send("PUT", rental + "/lines/2/period", "{\"days\": 3}").status());
        assertEquals(400, server.send("PUT", rental + "/lines/one/period", "{\"days\": 3}").status());
        assertEquals(400, server.send("PUT", rental + "/lines/1/period", "{\"days\": 1.5}").status());
        ApiTestServer.Answer period = server.send("PUT", rental + "/lines/1/period", "{\"days\": 3}");
        assertEquals(200, period.status());
        assertEquals("PERIOD_SET", period.text("status"));
        assertEquals("75.00", period.text("rentalFee"));
        assertEquals("2026-12-19", period.text("dueDate"));
        assertEquals("100.00", period.text("deposit"));
    }

    // TC-API-23: UC3 main success scenario through the system API: new customer, kayak for 3 days, end, cash payment;
    // the kayak is Rented and the new customer is saved with the rental
    @Test
    void rentalWithCash() {
        String rental = newRental();
        String customerID = server.send("POST", rental + "/customer", null).text("customerID");
        server.send("POST", rental + "/lines", "{\"serialNumber\": \"KY-0002\"}");
        server.send("PUT", rental + "/lines/1/period", "{\"days\": 3}");
        ApiTestServer.Answer totals = server.send("POST", rental + "/end", null);
        assertEquals(200, totals.status());
        assertEquals("75.00", totals.text("fee"));
        assertEquals("6.19", totals.text("tax"));          // 8.25 % of the fee, not of the deposit (BR-10)
        assertEquals("100.00", totals.text("deposit"));
        assertEquals("181.19", totals.text("total"));
        assertFalse(totals.json().path("taxToBeCorrected").asBoolean());

        assertEquals(422, server.send("POST", rental + "/payment",
                "{\"tenderType\": \"CASH\", \"amount\": \"100.00\"}").status());
        assertEquals(400, server.send("POST", rental + "/payment",
                "{\"tenderType\": \"GOLD\", \"amount\": \"200.00\"}").status());
        ApiTestServer.Answer paid = server.send("POST", rental + "/payment",
                "{\"tenderType\": \"CASH\", \"amount\": \"200.00\"}");
        assertEquals(200, paid.status());
        assertEquals("APPROVED", paid.text("result"));
        assertEquals("18.81", paid.text("changeDue"));
        assertFalse(paid.text("receiptNumber").isBlank());

        assertEquals(ItemStatus.RENTED, new SqliteItemRepository(db).findItem("KY-0002").orElseThrow().status());
        assertTrue(new SqliteTransactionRepository(db, "R01").findCustomer(customerID).isPresent());
        assertEquals(404, server.send("POST", rental + "/end", null).status());   // not in progress any more
    }

    // TC-API-24: end before every line has a period (409); cancel (204): the hold is removed, the kayak stays Available
    @Test
    void endTooEarlyAndCancel() {
        String rental = newRental();
        assertEquals(409, server.send("POST", rental + "/end", null).status());
        server.send("POST", rental + "/customer", null);
        server.send("POST", rental + "/lines", "{\"serialNumber\": \"KY-0002\"}");
        assertEquals(409, server.send("POST", rental + "/end", null).status());
        assertEquals(409, server.send("POST", rental + "/payment",
                "{\"tenderType\": \"CASH\", \"amount\": \"200.00\"}").status());

        assertEquals(204, server.send("DELETE", rental, null).status());
        assertEquals(List.of("KY-0002"), removedHolds);
        assertEquals(ItemStatus.AVAILABLE, new SqliteItemRepository(db).findItem("KY-0002").orElseThrow().status());
        assertEquals(404, server.send("DELETE", rental, null).status());
        assertEquals(201, server.send("POST", "/api/rentals", null).status());
    }
}
