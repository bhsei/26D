package com.newera.pos.domain.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.shared.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Unit tests of Register (Contracts 18 and 21): at most one open session (DR-09). The clock is fixed. */
class RegisterTest {

    static final Instant NOW = Instant.parse("2026-12-08T09:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final Employee CASHIER = new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true);

    // TC-UC4-80: a new register has no open session
    @Test
    void TC_UC4_80_new_register_has_no_session() {
        Register register = new Register("R-01", CLOCK);

        assertEquals("R-01", register.getRegisterID());
        assertNull(register.currentSession());
    }

    // TC-UC4-81: openSession creates an open session with cashier, start time now and the opening cash (Contract 18)
    @Test
    void TC_UC4_81_open_session_sets_cashier_time_and_opening_cash() {
        Register register = new Register("R-01", CLOCK);

        CashierSession session = register.openSession(CASHIER, Money.ofCents(10_000));

        assertSame(session, register.currentSession());
        assertSame(CASHIER, session.getCashier());
        assertEquals(NOW, session.getStartTime());
        assertEquals(Money.ofCents(10_000), session.getOpeningCash());
        assertTrue(session.isOpen());
        assertNull(session.getEndTime());
        assertTrue(session.getSessionID().startsWith("R-01-"));
    }

    // TC-UC4-82: a second open session on the same register is refused (DR-09)
    @Test
    void TC_UC4_82_second_open_session_is_refused() {
        Register register = new Register("R-01", CLOCK);
        register.openSession(CASHIER, Money.ZERO);

        assertThrows(IllegalStateException.class, () -> register.openSession(CASHIER, Money.ZERO));
    }

    // TC-UC4-83: endSession leaves the register without a session, and a new one can be opened with a new ID
    @Test
    void TC_UC4_83_end_session_allows_a_new_session() {
        Register register = new Register("R-01", CLOCK);
        String firstID = register.openSession(CASHIER, Money.ZERO).getSessionID();

        register.endSession();

        assertNull(register.currentSession());
        CashierSession next = register.openSession(CASHIER, Money.ZERO);
        assertNotEquals(firstID, next.getSessionID());
        assertFalse(register.currentSession() == null);
    }
}
