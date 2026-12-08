package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.EmployeeEntry;
import com.newera.pos.domain.store.EmployeeRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteEmployeeListTest {

    private SqliteDatabase db;
    private SqliteEmployeeList list;

    @BeforeEach
    void setUp() {
        db = LocalTestDb.withTestData();
        list = new SqliteEmployeeList(db, "R01");
    }

    @Test
    void findsAnEmployeeWithRoleAndPinHash() {
        EmployeeEntry e = list.find("E-200").orElseThrow();
        assertEquals("Test Manager", e.name());
        assertEquals(EmployeeRole.STORE_MANAGER, e.role());
        assertTrue(e.isActiveStoreManager());
        assertEquals("not-a-real-hash", e.pinHash());
    }

    @Test
    void anUnknownEmployeeIsNotFound() {
        assertTrue(list.find("E-999").isEmpty());
    }

    @Test
    void knowsWhenTheListWasCopiedLast() {
        assertEquals(Instant.parse("2026-12-03T07:00:00Z"), list.lastUpdate().orElseThrow());
    }

    @Test
    void thereIsNoLastUpdateBeforeTheFirstCopy() {
        assertTrue(new SqliteEmployeeList(LocalTestDb.empty(), "R01").lastUpdate().isEmpty());
    }

    @Test
    void replaceAllSubstitutesTheListAndSetsTheTime() {
        Instant before = Instant.now();
        list.replaceAll(List.of(new EmployeeEntry("E-300", "New Cashier", EmployeeRole.CASHIER, true, "h", "s")));
        assertTrue(list.find("E-100").isEmpty());
        assertTrue(list.find("E-300").orElseThrow().isActiveCashier());
        assertFalse(list.lastUpdate().orElseThrow().isBefore(before.minusSeconds(1)));
    }

    @Test
    void replaceAllWithAnEmptyPinKeepsTheEntry() {
        list.replaceAll(List.of(new EmployeeEntry("E-301", "No Pin", EmployeeRole.CASHIER, true, null, null)));
        assertFalse(list.find("E-301").orElseThrow().pinMatches("1234"));
    }

    @Test
    void aLocallyDisabledEmployeeCannotLogIn() {
        list.setLocallyDisabled("E-100", true, "E-200");
        assertFalse(list.find("E-100").orElseThrow().isActiveCashier());
        list.setLocallyDisabled("E-100", false, "E-200");
        assertTrue(list.find("E-100").orElseThrow().isActiveCashier());
    }

    @Test
    void disablingAnUnknownEmployeeIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> list.setLocallyDisabled("E-999", true, "E-200"));
    }
}
