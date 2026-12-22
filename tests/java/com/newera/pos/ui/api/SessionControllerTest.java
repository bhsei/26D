package com.newera.pos.ui.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.AccountingSender;
import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.SessionHandler;
import com.newera.pos.application.StartUpResult;
import com.newera.pos.application.StoreSyncJob;
import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.application.interfaces.SessionRepository;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.application.interfaces.AccountingSystem;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Register;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.technical.external.HRSystemAdapter;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.logging.EventLog;
import com.newera.pos.technical.logging.MemorySystemStatusBoard;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the routes of SessionController (system_interfaces.md §3.1, §3.8, §3.2) with the real SessionHandler, the HR
 * System stub behind its adapter and doubles for the storage (the SQLite is tested with the handlers). The cashier is E-100 (PIN 1234).
 */
class SessionControllerTest {

    static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    HRSystemStub hr;
    MemorySystemStatusBoard board;
    Map<String, Function<Object[], Object>> transactionAnswers;
    StartUpResult startUp;
    PrinterStatus printerAnswer;
    ApiTestServer server;

    @BeforeEach
    void setUp() {
        hr = new HRSystemStub();
        board = new MemorySystemStatusBoard();
        transactionAnswers = new HashMap<>();
        startUp = StartUpResult.ok("R01");
        printerAnswer = PrinterStatus.READY;
        Register register = new Register("R01", CLOCK);
        EventLog log = new EventLog();
        ScheduledExecutorService executor = Doubles.of(ScheduledExecutorService.class, Map.of());
        EmployeeList employees = Doubles.of(EmployeeList.class, Map.of());
        StoreDatabaseSync sync = Doubles.of(StoreDatabaseSync.class, Map.of());
        AccountingQueue queue = Doubles.of(AccountingQueue.class,
                Map.of("status", a -> new QueueStatus(1, NOW.minusSeconds(7_200), false, null, "T-1")));
        StoreSyncJob job = new StoreSyncJob(executor, sync, new AccountingSender(executor, queue,
                Doubles.of(AccountingSystem.class, Map.of()), log, CLOCK), log, CLOCK, board);
        CashDrawer drawer = (reason, employeeID) -> DrawerStatus.OPENED;
        ReceiptPrinter printer = receipt -> printerAnswer;
        SessionHandler handler = new SessionHandler(register, new Store("NewEra"),
                new ProductCatalog(Doubles.of(ItemRepository.class, Map.of())),
                new HRSystemAdapter(hr, log, Duration.ofMillis(500), board), employees,
                Doubles.of(SessionRepository.class, Map.of()),
                Doubles.of(TransactionRepository.class, transactionAnswers),
                Doubles.of(ItemRepository.class, Map.of()),
                Doubles.of(SettingsRepository.class, Map.of("current", a -> new Settings(new BigDecimal("0.0825")))),
                sync, Doubles.of(PaymentService.class, Map.of()), Doubles.of(CatalogSource.class, Map.of()), drawer,
                job, log, CLOCK, Runnable::run, queue, board, printer);
        server = new ApiTestServer(app -> new SessionController(handler, () -> startUp).addRoutes(app));
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private ApiTestServer.Answer login(String employeeID, String pin) {
        return server.send("POST", "/api/sessions", "{\"employeeID\": \"" + employeeID + "\", \"pin\": \"" + pin + "\"}");
    }

    // TC-API-40: UC4 main success scenario through the API: login, opening cash, close, counted cash, confirm (Contracts 17 to 21)
    @Test
    void sessionFromLoginToClose() {
        ApiTestServer.Answer logged = login("E-100", "1234");
        assertEquals(201, logged.status());
        assertEquals("Test Cashier", logged.text("cashierName"));
        assertTrue(logged.json().path("openingCashRequired").asBoolean());
        assertFalse(logged.json().has("localListUsed"));

        ApiTestServer.Answer opened = server.send("PUT", "/api/sessions/current/opening-cash", "{\"amount\": \"100.00\"}");
        assertEquals(200, opened.status());
        assertTrue(opened.text("sessionID").startsWith("R01-"));

        ApiTestServer.Answer closing = server.send("POST", "/api/sessions/current/close", null);
        assertEquals(200, closing.status());
        assertEquals("OPENED", closing.text("drawerStatus"));

        ApiTestServer.Answer counted = server.send("PUT", "/api/sessions/current/closing-cash", "{\"amount\": \"92.50\"}");
        assertEquals(200, counted.status());
        assertEquals("100.00", counted.text("expectedCash"));
        assertEquals("-7.50", counted.text("difference"));

        ApiTestServer.Answer closed = server.send("POST", "/api/sessions/current/confirm-close", null);
        assertEquals(200, closed.status());
        assertTrue(closed.json().path("toReview").asBoolean());          // 7.50 is more than 5.00 (BR-17)
    }

    // TC-API-41: wrong PIN, a store manager and an unknown ID are refused with the same 403 and the PIN is not in the answer (6a, 6b, NFR-07)
    @Test
    void loginRefused() {
        for (String[] attempt : new String[][] {{"E-100", "0000"}, {"E-200", "9999"}, {"E-999", "1234"}}) {
            ApiTestServer.Answer answer = login(attempt[0], attempt[1]);
            assertEquals(403, answer.status());
            assertEquals("LOGIN_REFUSED", answer.text("error"));
            assertFalse(answer.json().toString().contains(attempt[1]));
        }
    }

    // TC-API-42: the HR System is down and there is no local list: 503 "HR System not available" (6c2); a missing PIN is a 400
    @Test
    void loginWithHrSystemDown() {
        hr.setOffline(true);

        ApiTestServer.Answer answer = login("E-100", "1234");

        assertEquals(503, answer.status());
        assertEquals("HR_SYSTEM_NOT_AVAILABLE", answer.text("error"));
        assertEquals(400, server.send("POST", "/api/sessions", "{\"employeeID\": \"E-100\"}").status());
    }

    // TC-API-43: the opening cash is refused before the login (409), when negative (400, 8a) and when it is not an amount (400)
    @Test
    void openingCashRefused() {
        assertEquals(409, server.send("PUT", "/api/sessions/current/opening-cash", "{\"amount\": \"50.00\"}").status());

        login("E-100", "1234");
        assertEquals(400, server.send("PUT", "/api/sessions/current/opening-cash", "{\"amount\": \"-1.00\"}").status());
        assertEquals(400, server.send("PUT", "/api/sessions/current/opening-cash", "{\"amount\": \"ten\"}").status());
        assertEquals(200, server.send("PUT", "/api/sessions/current/opening-cash", "{\"amount\": \"0.00\"}").status());
        assertEquals(409, server.send("PUT", "/api/sessions/current/opening-cash", "{\"amount\": \"5.00\"}").status());
    }

    // TC-API-44: closing without a session, and confirming before the cash is counted, are 409 (Contracts 19, 21)
    @Test
    void closeOutOfOrder() {
        assertEquals("NO_SESSION", server.send("POST", "/api/sessions/current/close", null).text("error"));
        assertEquals(409, server.send("POST", "/api/sessions/current/confirm-close", null).status());

        login("E-100", "1234");
        server.send("PUT", "/api/sessions/current/opening-cash", "{\"amount\": \"100.00\"}");
        ApiTestServer.Answer answer = server.send("POST", "/api/sessions/current/confirm-close", null);
        assertEquals(409, answer.status());
        assertEquals("NO_CLOSING_CASH", answer.text("error"));
        assertEquals(400, server.send("PUT", "/api/sessions/current/closing-cash", "{\"amount\": \"-5.00\"}").status());
    }

    // TC-API-45: the start-up route gives the result of the start-up, and a failed start-up is a 503 without login (2a)
    @Test
    void startUpRoute() {
        ApiTestServer.Answer ok = server.send("POST", "/api/startup", null);
        assertEquals(200, ok.status());
        assertEquals("R01", ok.text("registerID"));

        startUp = StartUpResult.error();
        assertEquals(503, server.send("POST", "/api/startup", null).status());
    }

    // TC-API-46: the system status gives every system with its state, the store database and the warnings, and calls nothing (NFR-15)
    @Test
    void systemStatus() {
        board.report("Payment Service", true, NOW.minusSeconds(10));
        board.report("Tax Calculator", false, NOW.minusSeconds(5));

        ApiTestServer.Answer answer = server.send("GET", "/api/status", null);

        assertEquals(200, answer.status());
        assertEquals("Payment Service", answer.json().path("externalSystems").get(0).path("name").asText());
        assertEquals("AVAILABLE", answer.json().path("externalSystems").get(0).path("status").asText());
        assertEquals("NOT_AVAILABLE", answer.json().path("externalSystems").get(1).path("status").asText());
        assertEquals("UNKNOWN", answer.json().path("externalSystems").get(3).path("status").asText());
        assertTrue(answer.json().path("defaultTaxRateInUse").asBoolean());
        assertTrue(answer.json().path("accountingWarning").asBoolean());          // the oldest record waits 2 hours
        assertEquals("UNKNOWN", answer.json().path("storeDatabase").path("status").asText());
    }

    // TC-API-47: the pending refunds of the register with the kind of each one; another status is a 400 (FR-77)
    @Test
    void pendingRefunds() {
        transactionAnswers.put("findRefundsInState", a -> a[0] == RefundState.PENDING
                ? List.of(new PendingRefund("RET-1", "RETURN", "F-1", Money.ofCents(2_500), "REF-1", NOW))
                : List.of(new PendingRefund("RR-7", "RENTAL_RETURN", "F-7", Money.ofCents(4_000), null, NOW)));

        ApiTestServer.Answer answer = server.send("GET", "/api/refunds?status=PENDING&limit=20&offset=0", null);

        assertEquals(200, answer.status());
        assertEquals("RETURN", answer.json().path("refunds").get(0).path("kind").asText());
        assertEquals("RET-1", answer.json().path("refunds").get(0).path("id").asText());
        assertEquals("25.00", answer.json().path("refunds").get(0).path("amount").asText());
        assertEquals("PENDING", answer.json().path("refunds").get(0).path("status").asText());
        assertEquals("RET-1", server.send("GET", "/api/refunds", null).json().path("refunds").get(0).path("id").asText());   // default PENDING

        ApiTestServer.Answer refused = server.send("GET", "/api/refunds?status=NEEDS_APPROVAL", null);
        assertEquals(200, refused.status());
        assertEquals("RR-7", refused.json().path("refunds").get(0).path("id").asText());
        assertEquals("RENTAL_RETURN", refused.json().path("refunds").get(0).path("kind").asText());
        assertEquals("NEEDS_APPROVAL", refused.json().path("refunds").get(0).path("status").asText());
        assertEquals(400, server.send("GET", "/api/refunds?status=DONE", null).status());
        assertEquals(400, server.send("GET", "/api/refunds?status=CARD_REFUNDED", null).status());
        assertEquals(400, server.send("GET", "/api/refunds?limit=0", null).status());
    }

    // TC-API-48: reprint of the last receipt and of a receipt by number: the printer status is a 200; no receipt is a 404 (FR-17)
    @Test
    void reprint() {
        assertEquals(404, server.send("POST", "/api/receipts/last/print", null).status());
        assertEquals(404, server.send("POST", "/api/receipts/S-404/print", null).status());

        transactionAnswers.put("lastReceipt", a -> Optional.of(new Receipt("S-1", "SALE", NOW, List.of(), Money.ZERO,
                Money.ZERO, Money.ZERO, false, null, null, null, null, null)));
        transactionAnswers.put("findReceipt", a -> Optional.of(new Sale("S-7", NOW).getReceipt()));
        printerAnswer = PrinterStatus.NO_PAPER;

        assertEquals("NO_PAPER", server.send("POST", "/api/receipts/last/print", null).text("printerStatus"));
        assertEquals("NO_PAPER", server.send("POST", "/api/receipts/S-7/print", null).text("printerStatus"));
    }
}
