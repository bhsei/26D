package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Unit tests of the parts of RentalReturn that the repository needs (UC5 is written in W14). */
class RentalReturnTest {

    static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    @Test
    void newRentalReturnHasItsIDAndDateAndIsNotComplete() {
        RentalReturn r = new RentalReturn("R01-000050", NOW);
        assertEquals("R01-000050", r.transactionID());
        assertEquals(NOW, r.getDateTime());
        assertEquals(Money.ZERO, r.getSubtotal());
        assertFalse(r.isComplete());
        assertNull(r.getRentalLine());
        assertNull(r.getConfirmedBy());
        assertNull(r.getRefund());
        assertEquals("RENTAL_RETURN", r.transactionType());
    }

    @Test
    void settingTheRentalLineGivesTheRentalDataAndTheLineNumberForTheRepository() {
        Rental rental = new Rental("R01-000001", NOW);
        rental.addLine(RentalLineItemTest.drill("S1"));
        RentalLineItem second = rental.addLine(RentalLineItemTest.drill("S2"));
        RentalReturn r = new RentalReturn("R01-000050", NOW);
        RentalData data = r.setRentalLine(second);
        assertEquals("Drill", data.name());
        assertEquals(Money.ofCents(500), data.feePerDay());
        assertEquals("R01-000001", r.getRentalLine().rentalTransactionID());
        assertEquals(2, r.getRentalLine().lineNumber());
    }

    @Test
    void confirmDamageKeepsTheManager() {
        RentalReturn r = new RentalReturn("R01-000050", NOW);
        Employee manager = new Employee("M1", "Maria", EmployeeRole.STORE_MANAGER, true);
        r.confirmDamage(manager);
        assertEquals(manager, r.getConfirmedBy());
    }

    @Test
    void sessionCreatesTheRentalReturnAndKeepsIt() {
        CashierSession session = new CashierSession("S1", new Employee("C7", "Carlos", EmployeeRole.CASHIER, true),
                NOW, Money.ofCents(10000));
        RentalReturn r = session.createRentalReturn("R01-000051");
        assertEquals("R01-000051", r.transactionID());
        assertTrue(session.hasOpenTransaction());
    }
}
