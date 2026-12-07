package com.newera.pos.application.interfaces;

import com.newera.pos.domain.store.EmployeeRole;

/**
 * EmployeeCheck: answer of the HR System to a login or a store manager approval (system_interfaces.md §4.1, IR-08).
 * VALID with the name and the role; INVALID when the employee is not found, not active or the PIN is wrong
 * (the reason is not given, so the screen does not tell which one); NOT_AVAILABLE after the 5 s timeout,
 * after which the handler checks the local employee list (UC4 6c, IR-09).
 */
public record EmployeeCheck(Status status, String employeeID, String name, EmployeeRole role) {

    public enum Status { VALID, INVALID, NOT_AVAILABLE }

    public static EmployeeCheck valid(String employeeID, String name, EmployeeRole role) {
        return new EmployeeCheck(Status.VALID, employeeID, name, role);
    }

    public static EmployeeCheck invalid(String employeeID) {
        return new EmployeeCheck(Status.INVALID, employeeID, null, null);
    }

    public static EmployeeCheck notAvailable(String employeeID) {
        return new EmployeeCheck(Status.NOT_AVAILABLE, employeeID, null, null);
    }
}
