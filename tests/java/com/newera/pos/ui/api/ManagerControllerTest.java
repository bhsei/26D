package com.newera.pos.ui.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.ManagerHandler;
import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.Catalog;
import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.ConflictResolution;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.FlaggedProduct;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.RentalConflict;
import com.newera.pos.application.interfaces.SessionLookup;
import com.newera.pos.application.interfaces.SessionToReview;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Store;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.logging.EventLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the routes of ManagerController (system_interfaces.md §3.6) with the real ManagerHandler and ManagerApproval,
 * the HR System stub (manager E-200 with PIN 9999, cashier E-100 with PIN 1234) and doubles for the storage. The doubles
 * remember what they were asked, so a test can see that a refused request changed nothing.
 */
class ManagerControllerTest {

    static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");
    static final String MANAGER = "\"manager\": {\"employeeID\": \"E-200\", \"pin\": \"9999\"}";
    static final String CASHIER = "\"manager\": {\"employeeID\": \"E-100\", \"pin\": \"1234\"}";

    Map<String, Function<Object[], Object>> store;       // answers of the store database, set by each test
    Map<String, Function<Object[], Object>> queue;
    List<String> calls;
    CatalogImport importAnswer;
    ApiTestServer server;

    @BeforeEach
    void setUp() {
        calls = new ArrayList<>();
        store = new HashMap<>();
        queue = new HashMap<>();
        importAnswer = CatalogImport.noNewFile();
        StoreDatabaseSync sync = Doubles.of(StoreDatabaseSync.class, store);
        EmployeeList employees = Doubles.of(EmployeeList.class,
                Map.of("setLocallyDisabled", a -> { calls.add("disabled " + a[0] + "=" + a[1]); return null; }));
        ManagerApproval approval = new ManagerApproval(new HRSystemStub(), employees, new Store("NewEra"));
        ManagerHandler handler = new ManagerHandler(approval, sync, Doubles.of(ItemRepository.class,
                Map.of("listBelowThreshold", a -> List.of(new FlaggedProduct("P-1", "Tent", 2, 5)))), employees,
                Doubles.of(AccountingQueue.class, queue), Doubles.of(CatalogSource.class,
                        Map.of("importCatalog", a -> importAnswer)),
                Doubles.of(SettingsRepository.class, Map.of("current", a -> new Settings(new BigDecimal("0.0825")))),
                null, null, new EventLog());                          // no card refund in these tests
        server = new ApiTestServer(app -> new ManagerController(handler).addRoutes(app));
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private ApiTestServer.Answer post(String path, String fields) {
        return server.send("POST", path, "{" + fields + "}");
    }

    // TC-API-60: a request without manager, with a cashier or with a wrong PIN is a 403 on every route, and nothing is read or written (BR-04)
    @Test
    void notApprovedIsAlways403() {
        store.put("changeSetting", a -> { calls.add("changeSetting"); return StoreResult.OK; });
        String wrongPin = "\"manager\": {\"employeeID\": \"E-200\", \"pin\": \"0000\"}";
        String[][] routes = {{"POST", "/api/manager/flagged-products"}, {"POST", "/api/manager/rental-conflicts"},
                {"POST", "/api/manager/holds"}, {"POST", "/api/manager/sessions-to-review"},
                {"POST", "/api/manager/accounting-queue"}, {"PUT", "/api/settings/default-tax-rate"},
                {"PUT", "/api/employees/E-100/local-status"}, {"POST", "/api/catalog/imports"}};
        for (String[] route : routes) {
            String rest = ", \"rate\": \"0.08\", \"active\": false, \"file\": \"c.json\"";
            for (String manager : new String[] {"\"x\": 1", CASHIER, wrongPin}) {
                ApiTestServer.Answer answer = server.send(route[0], route[1], "{" + manager + rest + "}");
                assertEquals(403, answer.status(), route[1]);
                assertEquals("NOT_APPROVED", answer.text("error"));
                assertFalse(answer.json().toString().contains("1234"));
            }
        }
        assertTrue(calls.isEmpty());
    }

    // TC-API-61: the reorder list has the products below the threshold and the products to check; without store database only the first (FR-68)
    @Test
    void flaggedProducts() {
        store.put("listStockDifferences", a -> Page.notAvailable());

        ApiTestServer.Answer answer = post("/api/manager/flagged-products", MANAGER);

        assertEquals(200, answer.status());
        assertEquals("Tent", answer.json().path("belowThreshold").get(0).path("name").asText());
        assertFalse(answer.json().path("stockCheckAvailable").asBoolean());
        assertEquals(400, post("/api/manager/flagged-products", MANAGER + ", \"limit\": 500").status());
    }

    // TC-API-62: the lists of the store database answer items and hasMore with the page of the request, and 409 when it is down (AD-05)
    @Test
    void listsOfTheStoreDatabase() {
        store.put("listRentalConflicts", a -> Page.of(List.of(new RentalConflict("C-1", "SN-1", "T-1", "T-2", NOW)), true));
        store.put("listHolds", a -> Page.of(List.of(new ItemHold("SN-1", "R02", "T-3", NOW)), false));
        store.put("listSessionsToReview", a -> {
            calls.add("sessions " + a[0] + "/" + a[1]);
            return Page.of(List.of(new SessionToReview("S-1", "R02", "E-100", NOW, NOW, Money.ofCents(-700), false)), false);
        });

        ApiTestServer.Answer conflicts = post("/api/manager/rental-conflicts", MANAGER);
        assertEquals("C-1", conflicts.json().path("items").get(0).path("conflictID").asText());
        assertTrue(conflicts.json().path("hasMore").asBoolean());
        assertEquals("SN-1", post("/api/manager/holds", MANAGER).json().path("items").get(0).path("serialNumber").asText());
        ApiTestServer.Answer sessions = post("/api/manager/sessions-to-review", MANAGER + ", \"limit\": 5, \"offset\": 10");
        assertEquals("-7.00", sessions.json().path("items").get(0).path("difference").asText());
        assertEquals(List.of("sessions 5/10"), calls);

        store.put("listHolds", a -> Page.notAvailable());
        ApiTestServer.Answer down = post("/api/manager/holds", MANAGER);
        assertEquals(409, down.status());
        assertEquals("STORE_NOT_AVAILABLE", down.text("error"));
    }

    // TC-API-63: resolving a conflict needs a reason (400); no open conflict and a store that is down are 409 (AD-05, QA-16)
    @Test
    void resolveRentalConflict() {
        store.put("resolveRentalConflict", a -> {
            calls.add("resolve " + a[0] + "/" + a[1] + "/" + a[2]);
            return new ConflictResolution("C-OPEN".equals(a[0]) ? StoreResult.OK : "C-DOWN".equals(a[0]) ? StoreResult.NOT_AVAILABLE
                    : StoreResult.NOT_TO_REVIEW, null);
        });

        assertEquals(400, post("/api/manager/rental-conflicts/C-OPEN/resolve", MANAGER).status());
        assertEquals(200, post("/api/manager/rental-conflicts/C-OPEN/resolve",
                MANAGER + ", \"reason\": \"customer called\"").status());
        assertEquals("CONFLICT_NOT_OPEN", post("/api/manager/rental-conflicts/C-OLD/resolve",
                MANAGER + ", \"reason\": \"x\"").text("error"));
        assertEquals("STORE_NOT_AVAILABLE", post("/api/manager/rental-conflicts/C-DOWN/resolve",
                MANAGER + ", \"reason\": \"x\"").text("error"));
        assertEquals(List.of("resolve C-OPEN/E-200/customer called", "resolve C-OLD/E-200/x", "resolve C-DOWN/E-200/x"), calls);
    }

    // TC-API-64: resending the refused record is a 200; a record that is not the refused first one is a 409 (AD-06)
    @Test
    void resendAccountingRecord() {
        queue.put("resend", a -> {
            if (!"T-5".equals(a[0])) {
                throw new IllegalStateException("The record " + a[0] + " is not the refused first record of the queue");
            }
            calls.add("resend " + a[0] + "/" + a[1]);
            return null;
        });

        assertEquals(200, post("/api/manager/accounting-queue/T-5/resend", MANAGER + ", \"reason\": \"tax fixed\"").status());
        ApiTestServer.Answer other = post("/api/manager/accounting-queue/T-9/resend", MANAGER + ", \"reason\": \"x\"");
        assertEquals(409, other.status());
        assertEquals(List.of("resend T-5/E-200"), calls);
    }

    // TC-API-65: removing a hold: 200, 404 when the item has no hold, 409 when it is rented now (AD-05)
    @Test
    void removeHold() {
        store.put("listHolds", a -> Page.of(List.of(new ItemHold("SN-1", "R02", "T-3", NOW),
                new ItemHold("SN-2", "R02", "T-4", NOW)), false));
        store.put("findOpenRentalOfItem", a -> "SN-2".equals(a[0])
                ? com.newera.pos.application.interfaces.RentalResult.found(new com.newera.pos.domain.transactions.Rental("T-4", NOW))
                : com.newera.pos.application.interfaces.RentalResult.notFound());
        store.put("removeHold", a -> { calls.add("removeHold " + a[0] + "/" + a[1]); return null; });
        String reason = MANAGER + ", \"reason\": \"register crashed\"";

        assertEquals(200, post("/api/manager/holds/SN-1/removal", reason).status());
        assertEquals("HOLD_NOT_FOUND", post("/api/manager/holds/SN-9/removal", reason).text("error"));
        assertEquals(409, post("/api/manager/holds/SN-2/removal", reason).status());
        assertEquals(List.of("removeHold SN-1/T-3"), calls);
    }

    // TC-API-66: the default tax rate is a fraction between 0 and 1: 200; "8.25" or "abc" is a 400; a store that is down is a 409 (FR-69)
    @Test
    void changeDefaultTaxRate() {
        store.put("changeSetting", a -> { calls.add("setting " + a[0] + "=" + a[1] + "/" + a[2]); return StoreResult.OK; });

        ApiTestServer.Answer ok = server.send("PUT", "/api/settings/default-tax-rate", "{" + MANAGER + ", \"rate\": \"0.0825\"}");
        assertEquals(200, ok.status());
        assertEquals("0.0825", ok.text("rate"));
        assertEquals(400, server.send("PUT", "/api/settings/default-tax-rate", "{" + MANAGER + ", \"rate\": \"8.25\"}").status());
        assertEquals(400, server.send("PUT", "/api/settings/default-tax-rate", "{" + MANAGER + ", \"rate\": \"abc\"}").status());
        assertEquals(400, server.send("PUT", "/api/settings/default-tax-rate", "{" + MANAGER + "}").status());
        assertEquals(List.of("setting default_tax_rate=0.0825/E-200"), calls);

        store.put("changeSetting", a -> StoreResult.NOT_AVAILABLE);
        assertEquals(409, server.send("PUT", "/api/settings/default-tax-rate", "{" + MANAGER + ", \"rate\": \"0.07\"}").status());
    }

    // TC-API-67: active false disables and true enables the employee in the local list; another value is a 400 (FR-70)
    @Test
    void employeeLocalStatus() {
        assertEquals(200, server.send("PUT", "/api/employees/E-100/local-status", "{" + MANAGER + ", \"active\": false}").status());
        assertEquals(200, server.send("PUT", "/api/employees/E-100/local-status", "{" + MANAGER + ", \"active\": true}").status());
        assertEquals(400, server.send("PUT", "/api/employees/E-100/local-status", "{" + MANAGER + ", \"active\": \"no\"}").status());
        assertEquals(400, server.send("PUT", "/api/employees/E-100/local-status", "{" + MANAGER + "}").status());
        assertEquals(List.of("disabled E-100=true", "disabled E-100=false"), calls);
    }

    // TC-API-68: the review of a session: 200, 400 without reason, 404 unknown, 409 not to review (Contract 29)
    @Test
    void confirmSessionReview() {
        store.put("findSessionToReview", a -> switch ((String) a[0]) {
            case "S-1" -> SessionLookup.TO_REVIEW;
            case "S-2" -> SessionLookup.NOT_TO_REVIEW;
            case "S-3" -> SessionLookup.NOT_AVAILABLE;
            default -> SessionLookup.NOT_FOUND;
        });
        store.put("recordSessionReview", a -> { calls.add("review " + a[0] + "/" + a[1] + "/" + a[2]); return StoreResult.OK; });
        String reason = MANAGER + ", \"reason\": \"counted again\"";

        assertEquals(200, post("/api/sessions/S-1/review", reason).status());
        assertEquals(400, post("/api/sessions/S-1/review", MANAGER).status());
        assertEquals(404, post("/api/sessions/S-X/review", reason).status());
        assertEquals("NOT_TO_REVIEW", post("/api/sessions/S-2/review", reason).text("error"));
        assertEquals("STORE_NOT_AVAILABLE", post("/api/sessions/S-3/review", reason).text("error"));
        assertEquals(403, post("/api/sessions/S-1/review", CASHIER + ", \"reason\": \"x\"").status());
        assertEquals(List.of("review S-1/E-200/counted again"), calls);
    }

    // TC-API-69: the catalog import: the number of products, 422 with the fields that are wrong, 409 for a file or a store that is not available (IR-17)
    @Test
    void importCatalog() {
        store.put("writeCatalog", a -> { calls.add("write " + a[2]); return StoreResult.OK; });
        importAnswer = CatalogImport.valid(new Catalog(), new CatalogFileInfo("catalog.json", NOW));
        ApiTestServer.Answer ok = post("/api/catalog/imports", MANAGER + ", \"file\": \"catalog.json\"");
        assertEquals(200, ok.status());
        assertEquals("IMPORTED", ok.text("status"));

        importAnswer = CatalogImport.rejected("price of P-2");
        ApiTestServer.Answer rejected = post("/api/catalog/imports", MANAGER + ", \"file\": \"catalog.json\"");
        assertEquals(422, rejected.status());
        assertTrue(rejected.text("message").contains("price of P-2"));

        importAnswer = CatalogImport.notAvailable("share down");
        assertEquals("CATALOG_FILE_NOT_AVAILABLE", post("/api/catalog/imports", MANAGER + ", \"file\": \"c.json\"").text("error"));
        assertEquals(400, post("/api/catalog/imports", MANAGER).status());
        assertEquals(List.of("write E-200"), calls);
    }

    // TC-API-70: the status of the Accounting queue, with the refused first record and its reason (FR-76)
    @Test
    void accountingQueueStatus() {
        queue.put("status", a -> new QueueStatus(2, NOW, true, "field tax", "T-5"));

        ApiTestServer.Answer answer = post("/api/manager/accounting-queue", MANAGER);

        assertEquals(200, answer.status());
        assertEquals(2, answer.json().path("waiting").asInt());
        assertTrue(answer.json().path("firstRejected").asBoolean());
        assertEquals("T-5", answer.text("firstTransactionID"));
    }
}
