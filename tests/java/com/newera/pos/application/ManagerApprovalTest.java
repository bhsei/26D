package com.newera.pos.application;

import static com.newera.pos.application.Uc4Fakes.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.Uc4Fakes.FakeEmployeeList;
import com.newera.pos.application.Uc4Fakes.FakeHR;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Unit tests of ManagerApproval (BR-04, NFR-07, FR-45): the HR System checks; the local list is the fallback. */
class ManagerApprovalTest {

    FakeHR hr;
    FakeEmployeeList employees;
    Store store;
    ManagerApproval approval;

    @BeforeEach
    void setUp() {
        hr = new FakeHR();
        employees = new FakeEmployeeList();
        store = new Store("NewEra");
        approval = new ManagerApproval(hr, employees, store);
    }

    // TC-UC4-72: a store manager with the right PIN is approved and the store knows the manager (BR-04)
    @Test
    void TC_UC4_72_store_manager_is_approved() {
        ApprovalResult result = approval.check("E-200", "9999");

        assertEquals(ApprovalResult.Status.OK, result.status());
        assertEquals("E-200", result.manager().getEmployeeID());
        assertTrue(result.manager().isStoreManager());
        assertSame(result.manager(), store.findEmployee("E-200"));
    }

    // TC-UC4-73: the Employee object of an already known manager is reused
    @Test
    void TC_UC4_73_known_manager_is_reused() {
        Employee known = store.addEmployee(new Employee("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true));

        assertSame(known, approval.check("E-200", "9999").manager());
    }

    // TC-UC4-74: a cashier is not a store manager, even with the right PIN (NFR-07)
    @Test
    void TC_UC4_74_cashier_is_refused() {
        ApprovalResult result = approval.check("E-100", "1234");

        assertEquals(ApprovalResult.Status.REFUSED, result.status());
        assertNull(result.manager());
    }

    // TC-UC4-75: an unknown manager, an inactive one and a wrong PIN are refused (BR-04)
    @Test
    void TC_UC4_75_unknown_inactive_or_wrong_pin_is_refused() {
        hr.add("E-201", "Former Manager", EmployeeRole.STORE_MANAGER, false, "5555");

        assertEquals(ApprovalResult.Status.REFUSED, approval.check("E-999", "9999").status());
        assertEquals(ApprovalResult.Status.REFUSED, approval.check("E-201", "5555").status());
        assertEquals(ApprovalResult.Status.REFUSED, approval.check("E-200", "0000").status());
        assertNull(store.findEmployee("E-200"));                     // a refused check teaches the store nothing
    }

    // TC-UC4-76: HR System not available: the manager is checked with the salted hash of the local list (UC4 6c4, FR-45)
    @Test
    void TC_UC4_76_local_list_is_used_when_hr_not_available() {
        hr.available = false;
        employees.entries.put("E-200", entry("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true, "9999"));

        ApprovalResult result = approval.check("E-200", "9999");

        assertEquals(ApprovalResult.Status.OK, result.status());
        assertEquals("Test Manager", result.manager().getName());
    }

    // TC-UC4-77: with the local list a wrong PIN, a cashier, an inactive manager or an unknown ID are refused (FR-45)
    @Test
    void TC_UC4_77_local_list_refuses_wrong_pin_cashier_inactive_and_unknown() {
        hr.available = false;
        employees.entries.put("E-200", entry("E-200", "Manager", EmployeeRole.STORE_MANAGER, true, "9999"));
        employees.entries.put("E-100", entry("E-100", "Cashier", EmployeeRole.CASHIER, true, "1234"));
        employees.entries.put("E-201", entry("E-201", "Former", EmployeeRole.STORE_MANAGER, false, "5555"));

        assertEquals(ApprovalResult.Status.REFUSED, approval.check("E-200", "0000").status());
        assertEquals(ApprovalResult.Status.REFUSED, approval.check("E-100", "1234").status());
        assertEquals(ApprovalResult.Status.REFUSED, approval.check("E-201", "5555").status());
        assertEquals(ApprovalResult.Status.REFUSED, approval.check("E-999", "9999").status());
    }

    // TC-UC4-78: the result of a check never contains the PIN (NFR-08)
    @Test
    void TC_UC4_78_result_does_not_contain_the_pin() {
        ApprovalResult result = approval.check("E-200", "9999");

        assertFalse(result.toString().contains("9999"));
    }
}
