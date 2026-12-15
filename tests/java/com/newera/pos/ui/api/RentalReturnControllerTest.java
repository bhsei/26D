package com.newera.pos.ui.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.newera.pos.application.CashPaymentMethod;
import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.PaymentMethods;
import com.newera.pos.application.RentalReturnHandler;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.RentalsResult;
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
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import com.newera.pos.technical.storage.SqliteDatabase;
import com.newera.pos.technical.storage.SqliteEmployeeList;
import com.newera.pos.technical.storage.SqliteSettingsRepository;
import com.newera.pos.technical.storage.SqliteTransactionRepository;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the routes of RentalReturnController (system_interfaces.md §3.5) with the real RentalReturnHandler and the
 * local database with the test data: the rental R01-000002 of the kayak KY-0001 (customer R01-C000001, due
 * 6 Dec 2026, deposit 100.00, fee 25.00 per day, paid in cash). The store database is a fake (DC-01).
 */
class RentalReturnControllerTest {

    /** 16 Dec 2026: the kayak is 10 days late, so the late fee and its tax (270.63) are larger than the deposit (7b). */
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC);

    SqliteDatabase db;
    ApiTestServer server;
    boolean storeDown;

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
        RentalReturnHandler handler = new RentalReturnHandler(session, new SqliteTransactionRepository(db, "R01"),
                storeSync(), new TaxCalculatorStub(), new SqliteSettingsRepository(db), methods,
                new ReceiptPrinterDriver(), approval, new PaymentServiceStub(), CLOCK);
        server = new ApiTestServer(app -> new RentalReturnController(() -> handler).addRoutes(app));
    }

    /** The store database knows no other rental; it can be down. */
    StoreDatabaseSync storeSync() {
        return (StoreDatabaseSync) Proxy.newProxyInstance(StoreDatabaseSync.class.getClassLoader(),
                new Class<?>[] {StoreDatabaseSync.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "findOpenRentalOfItem" -> storeDown ? RentalResult.notAvailable() : RentalResult.notFound();
                    case "findOpenRentalsOfCustomer" -> storeDown ? RentalsResult.notAvailable()
                            : RentalsResult.found(List.of());
                    case "findTransaction" -> storeDown ? TransactionResult.notAvailable() : TransactionResult.notFound();
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @AfterEach
    void tearDown() {
        server.close();
        db.close();
    }

    // TC-API-10: UC5 with 5b and 7b through the system API: the customer has no receipt, the cashier lists the open
    // rentals of the customer, selects one, the item is late, the customer pays the amount still due in cash
    @Test
    void rentalOfCustomerLateAndPaid() {
        ApiTestServer.Answer created = server.send("POST", "/api/rental-returns", null);
        assertEquals(201, created.status());
        String rr = "/api/rental-returns/" + created.text("rentalReturnID");

        assertEquals(404, server.send("GET", "/api/rentals?customerID=R01-C999999&open=true", null).status());
        ApiTestServer.Answer list = server.send("GET", "/api/rentals?customerID=R01-C000001&open=true", null);
        assertEquals(200, list.status());
        assertEquals("R01-000002", list.json().path("rentals").get(0).path("rentalID").asText());
        assertEquals("2026-12-06", list.json().path("rentals").get(0).path("dueDate").asText());

        assertEquals("RENTAL_NOT_OPEN", server.send("PUT", rr + "/selected-rental", "{\"rentalID\": \"R01-000001\"}")
                .text("error"));
        ApiTestServer.Answer selected = server.send("PUT", rr + "/selected-rental", "{\"rentalID\": \"R01-000002\"}");
        assertEquals(200, selected.status());
        assertEquals("KY-0001", selected.text("serialNumber"));
        assertEquals("100.00", selected.text("deposit"));

        assertEquals(400, server.send("PUT", rr + "/condition", "{\"condition\": \"BROKEN\"}").status());
        ApiTestServer.Answer condition = server.send("PUT", rr + "/condition", "{\"condition\": \"UNDAMAGED\"}");
        assertEquals(200, condition.status());
        assertEquals(10, condition.json().path("daysLate").asInt());
        assertEquals("250.00", condition.text("lateFee"));
        assertEquals("0.00", condition.text("refundTotal"));
        String due = condition.text("amountDue");
        assertEquals(409, server.send("POST", rr + "/confirm", null).status());   // the amount due comes first

        ApiTestServer.Answer paid = server.send("POST", rr + "/payment",
                "{\"tenderType\": \"CASH\", \"amount\": \"" + due + "\"}");
        assertEquals(200, paid.status());
        assertEquals("APPROVED", paid.text("result"));
        assertEquals("0.00", paid.text("changeDue"));
        assertEquals("ALREADY_PAID", server.send("POST", rr + "/payment",
                "{\"tenderType\": \"CASH\", \"amount\": \"" + due + "\"}").text("error"));

        ApiTestServer.Answer confirmed = server.send("POST", rr + "/confirm", null);
        assertEquals(200, confirmed.status());
        assertFalse(confirmed.text("receiptNumber").isBlank());
        assertEquals(404, server.send("DELETE", rr, null).status());
    }

    // TC-API-11: found by serial number; the store database is down when listing the rentals of a customer (409)
    @Test
    void serialNumberAndStoreDown() {
        String rr = "/api/rental-returns/" + server.send("POST", "/api/rental-returns", null).text("rentalReturnID");
        storeDown = true;
        ApiTestServer.Answer list = server.send("GET", "/api/rentals?customerID=R01-C000001&open=true", null);
        assertEquals(409, list.status());
        assertEquals("STORE_NOT_AVAILABLE", list.text("error"));
        assertEquals(1, list.json().path("rentals").size());
        // KY-0002 is not rented on this register, and the store database cannot say if another register rented it
        assertEquals("RENTAL_NOT_AVAILABLE", server.send("PUT", rr + "/rental", "{\"code\": \"KY-0002\"}").text("error"));
        storeDown = false;
        assertEquals(404, server.send("PUT", rr + "/rental", "{\"code\": \"KY-0002\"}").status());
        ApiTestServer.Answer found = server.send("PUT", rr + "/rental", "{\"code\": \"KY-0001\"}");
        assertEquals(200, found.status());
        assertEquals("R01-C000001", found.text("customerID"));
        assertEquals(400, server.send("GET", "/api/rentals", null).status());
        assertEquals(204, server.send("DELETE", rr, null).status());
    }

    // TC-API-12: a damaged item needs a store manager (403 with a wrong PIN); the whole deposit is kept
    @Test
    void damagedItem() {
        String rr = "/api/rental-returns/" + server.send("POST", "/api/rental-returns", null).text("rentalReturnID");
        server.send("PUT", rr + "/rental", "{\"code\": \"R01-000002\"}");
        ApiTestServer.Answer condition = server.send("PUT", rr + "/condition",
                "{\"condition\": \"DAMAGED\", \"damageNote\": \"hole in the hull\"}");
        assertEquals("DAMAGE_PENDING", condition.text("status"));
        assertEquals(403, server.send("POST", rr + "/damage-confirmation",
                "{\"manager\": {\"employeeID\": \"E-200\", \"pin\": \"1111\"}}").status());
        ApiTestServer.Answer confirmed = server.send("POST", rr + "/damage-confirmation",
                "{\"manager\": {\"employeeID\": \"E-200\", \"pin\": \"9999\"}}");
        assertEquals(200, confirmed.status());
        assertEquals("0.00", confirmed.text("refundTotal"));
        assertEquals("NOT_ENDED", server.send("POST", rr + "/payment",
                "{\"tenderType\": \"CASH\", \"amount\": \"1.00\"}").text("error"));
        assertEquals(200, server.send("POST", rr + "/confirm", null).status());
    }

    // TC-API-13: refund status and cash approval of a rental return without a saved refund (409); no manager (403)
    @Test
    void refundRoutes() {
        assertEquals(404, server.send("GET", "/api/rental-returns/R01-000099/refund", null).status());
        assertEquals(409, server.send("POST", "/api/rental-returns/R01-000099/refund-status", null).status());
        assertEquals(403, server.send("POST", "/api/rental-returns/R01-000099/cash-approval",
                "{\"reason\": \"card closed\"}").status());
        assertEquals(409, server.send("POST", "/api/rental-returns/R01-000099/cash-approval",
                "{\"reason\": \"card closed\", \"manager\": {\"employeeID\": \"E-200\", \"pin\": \"9999\"}}").status());
    }
}
