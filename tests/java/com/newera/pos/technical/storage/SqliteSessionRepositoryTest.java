package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteSessionRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-03T17:00:00Z");

    private SqliteDatabase db;
    private SqliteSessionRepository sessions;

    @BeforeEach
    void setUp() {
        db = LocalTestDb.withTestData();
        sessions = new SqliteSessionRepository(db, "R01");
    }

    @Test
    void findsTheOpenSessionWithItsCashier() {
        CashierSession s = sessions.findOpen().orElseThrow();
        assertEquals("R01-S0001", s.getSessionID());
        assertEquals("Test Cashier", s.getCashier().getName());
        assertEquals(Instant.parse("2026-12-03T08:00:00Z"), s.getStartTime());
        assertEquals(Money.ofCents(20000), s.getOpeningCash());
        assertTrue(s.isOpen());
    }

    @Test
    void thereIsNoOpenSessionOnAnEmptyRegister() {
        assertTrue(new SqliteSessionRepository(LocalTestDb.empty(), "R01").findOpen().isEmpty());
    }

    @Test
    void aClosedSessionIsNotOpenAnyMoreAndKeepsTheClosingCount() {
        CashierSession s = sessions.findOpen().orElseThrow();
        s.recordClosingCash(Money.ofCents(25000));
        assertTrue(s.close(NOW));
        sessions.close(s);
        assertTrue(sessions.findOpen().isEmpty());
        assertEquals("2026-12-03T17:00:00Z", LocalTestDb.text(db, "SELECT end_time FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals(25000, LocalTestDb.count(db, "SELECT closing_cash_cents FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals(5000, LocalTestDb.count(db, "SELECT difference_cents FROM cashier_session WHERE session_id = 'R01-S0001'"));
        assertEquals(1, LocalTestDb.count(db, "SELECT to_review FROM cashier_session WHERE session_id = 'R01-S0001'"));
    }

    @Test
    void aSessionWithoutDifferenceIsNotToReview() {
        CashierSession s = sessions.findOpen().orElseThrow();
        s.recordClosingCash(Money.ofCents(20000));
        assertFalse(s.close(NOW));
        sessions.close(s);
        assertEquals(0, LocalTestDb.count(db, "SELECT to_review FROM cashier_session WHERE session_id = 'R01-S0001'"));
    }

    @Test
    void anInterruptedSessionIsSavedAsInterrupted() {
        CashierSession s = sessions.findOpen().orElseThrow();
        s.interrupt(NOW);
        sessions.close(s);
        assertEquals(1, LocalTestDb.count(db, "SELECT is_interrupted FROM cashier_session WHERE session_id = 'R01-S0001'"));
    }

    @Test
    void opensANewSessionAndQueuesItForTheStoreDatabase() {
        int queued = LocalTestDb.count(db, "SELECT count(*) FROM store_sync_list WHERE kind = 'SESSION'");
        Employee manager = new Employee("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true);
        sessions.open(new CashierSession("R01-S0002", manager, NOW, Money.ofCents(15000)));
        assertEquals(queued + 1, LocalTestDb.count(db, "SELECT count(*) FROM store_sync_list WHERE kind = 'SESSION'"));
        assertEquals("R01-S0002", LocalTestDb.text(db,
                "SELECT record_id FROM store_sync_list WHERE kind = 'SESSION' ORDER BY seq DESC LIMIT 1"));
        assertNull(LocalTestDb.text(db, "SELECT end_time FROM cashier_session WHERE session_id = 'R01-S0002'"));
    }

    @Test
    void theSameSessionCannotBeOpenedTwice() {
        CashierSession again = new CashierSession("R01-S0001", new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true),
                NOW, Money.ofCents(1));
        assertThrows(StorageException.class, () -> sessions.open(again));
    }

    @Test
    void closingASessionThatWasNeverOpenedIsAnError() {
        CashierSession unknown = new CashierSession("R01-S9999", new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true),
                NOW, Money.ofCents(1));
        assertThrows(IllegalStateException.class, () -> sessions.close(unknown));
    }

    @Test
    void aSessionOfAnotherRegisterIsNotFound() {
        assertTrue(new SqliteSessionRepository(db, "R02").findOpen().isEmpty());
    }
}
