package com.newera.pos.application.interfaces;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.technical.external.stub.HRSystemStub;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of the checks of EmployeeEntry (local employee list, DR-11). The salted hash is made with the same
 * function as the HR System stub, so the two formats cannot drift apart without a failing test.
 */
class EmployeeEntryTest {

    static final String SALT = "c2FsdC1mb3ItdGVzdHM=";   // any Base64 text

    static EmployeeEntry entry(EmployeeRole role, boolean active, String pin) {
        return new EmployeeEntry("E-1", "Name", role, active, HRSystemStub.hash(pin, SALT), SALT);
    }

    // TC-UC4-95: the correct PIN matches the salted hash (DR-11)
    @Test
    void TC_UC4_95_correct_pin_matches() {
        assertTrue(entry(EmployeeRole.CASHIER, true, "1234").pinMatches("1234"));
    }

    // TC-UC4-96: a wrong, empty or missing PIN does not match (6b, 6c3)
    @Test
    void TC_UC4_96_wrong_pin_does_not_match() {
        EmployeeEntry entry = entry(EmployeeRole.CASHIER, true, "1234");

        assertFalse(entry.pinMatches("1235"));
        assertFalse(entry.pinMatches(""));
        assertFalse(entry.pinMatches(null));
    }

    // TC-UC4-97: an entry without hash or salt never matches
    @Test
    void TC_UC4_97_entry_without_hash_never_matches() {
        assertFalse(new EmployeeEntry("E-1", "N", EmployeeRole.CASHIER, true, null, null).pinMatches("1234"));
        assertFalse(new EmployeeEntry("E-1", "N", EmployeeRole.CASHIER, true, "x", "not base64 !!").pinMatches("1234"));
    }

    // TC-UC4-98: only an active cashier is an active cashier, only an active store manager an active store manager
    @Test
    void TC_UC4_98_role_checks_need_an_active_employee() {
        assertTrue(entry(EmployeeRole.CASHIER, true, "1").isActiveCashier());
        assertFalse(entry(EmployeeRole.CASHIER, false, "1").isActiveCashier());
        assertFalse(entry(EmployeeRole.STORE_MANAGER, true, "1").isActiveCashier());
        assertTrue(entry(EmployeeRole.STORE_MANAGER, true, "1").isActiveStoreManager());
        assertFalse(entry(EmployeeRole.STORE_MANAGER, false, "1").isActiveStoreManager());
        assertFalse(entry(EmployeeRole.CASHIER, true, "1").isActiveStoreManager());
    }

    // TC-UC4-99: the text of an entry never contains the hash (NFR-08)
    @Test
    void TC_UC4_99_to_string_hides_the_hash() {
        EmployeeEntry entry = entry(EmployeeRole.CASHIER, true, "1234");

        assertFalse(entry.toString().contains(entry.pinHash()));
        assertFalse(entry.toString().contains(entry.pinSalt()));
    }
}
