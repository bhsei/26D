package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeEntry;
import com.newera.pos.application.interfaces.EmployeeListResult;
import com.newera.pos.domain.store.EmployeeRole;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class HRSystemStubTest {

    private final HRSystemStub stub = new HRSystemStub();

    @Test
    void acceptsTheTestCashierAndTheTestManager() {
        assertEquals(EmployeeCheck.valid("E-100", "Test Cashier", EmployeeRole.CASHIER), stub.checkEmployee("E-100", "1234"));
        assertEquals(EmployeeCheck.valid("E-200", "Test Manager", EmployeeRole.STORE_MANAGER), stub.checkEmployee("E-200", "9999"));
    }

    @Test
    void refusesAWrongPinAnUnknownEmployeeAndAnInactiveEmployee() {
        assertEquals(EmployeeCheck.Status.INVALID, stub.checkEmployee("E-100", "0000").status());
        assertEquals(EmployeeCheck.Status.INVALID, stub.checkEmployee("E-999", "1234").status());
        assertEquals(EmployeeCheck.Status.INVALID, stub.checkEmployee("E-300", "1111").status());
        assertEquals(EmployeeCheck.Status.INVALID, stub.checkEmployee("E-100", null).status());
    }

    @Test
    void sendsTheListWithTheSaltedHashOfThePinOnly() {
        EmployeeListResult result = stub.employeeList();

        assertEquals(EmployeeListResult.Status.OK, result.status());
        assertEquals(List.of("E-100", "E-200", "E-300"), result.employees().stream().map(EmployeeEntry::employeeID).toList());
        EmployeeEntry cashier = result.employees().get(0);
        assertNotEquals("1234", cashier.pinHash());
        assertEquals(HRSystemStub.hash("1234", cashier.pinSalt()), cashier.pinHash());
        assertFalse(cashier.toString().contains(cashier.pinHash()));
    }

    @Test
    void usesADifferentSaltForEveryEmployee() {
        stub.addEmployee("E-400", "Same Pin", EmployeeRole.CASHIER, true, "1234");
        List<EmployeeEntry> list = stub.employeeList().employees();

        assertNotEquals(list.get(0).pinSalt(), list.get(3).pinSalt());
        assertNotEquals(list.get(0).pinHash(), list.get(3).pinHash());
    }
}
