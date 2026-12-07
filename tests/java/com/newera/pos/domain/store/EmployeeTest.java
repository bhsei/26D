package com.newera.pos.domain.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Unit tests of Employee: the role checks of the login (UC4 6a) and of the approvals (BR-04). */
class EmployeeTest {

    // TC-UC4-90: an active cashier is a cashier and not a store manager
    @Test
    void TC_UC4_90_active_cashier() {
        Employee cashier = new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true);

        assertEquals("E-100", cashier.getEmployeeID());
        assertEquals("Test Cashier", cashier.getName());
        assertTrue(cashier.isCashier());
        assertFalse(cashier.isStoreManager());
    }

    // TC-UC4-91: an active store manager is a store manager and not a cashier
    @Test
    void TC_UC4_91_active_store_manager() {
        Employee manager = new Employee("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true);

        assertTrue(manager.isStoreManager());
        assertFalse(manager.isCashier());
    }

    // TC-UC4-92: an employee who is not active is neither (UC4 6a: "not an active cashier")
    @Test
    void TC_UC4_92_inactive_employee_has_no_role() {
        Employee former = new Employee("E-300", "Former", EmployeeRole.CASHIER, false);

        assertFalse(former.isActive());
        assertFalse(former.isCashier());
        assertFalse(former.isStoreManager());
    }
}
