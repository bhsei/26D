package com.newera.pos.domain.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

/** Unit tests of Store: it knows the employees that the HR System accepted. */
class StoreTest {

    // TC-UC4-93: an unknown employee is not found (the caller gets null)
    @Test
    void TC_UC4_93_unknown_employee_is_null() {
        Store store = new Store("NewEra");

        assertNull(store.findEmployee("E-100"));
    }

    // TC-UC4-94: an employee that was added is found again, and the first one is kept when added twice
    @Test
    void TC_UC4_94_added_employee_is_found_and_not_replaced() {
        Store store = new Store("NewEra");
        Employee first = new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true);
        Employee second = new Employee("E-100", "Other Name", EmployeeRole.CASHIER, true);

        assertSame(first, store.addEmployee(first));
        assertSame(first, store.addEmployee(second));
        assertSame(first, store.findEmployee("E-100"));
        assertEquals("NewEra", store.getName());
    }
}
