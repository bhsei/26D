package com.newera.pos.application.interfaces;

import java.util.List;

/**
 * EmployeeListResult: answer of the HR System to {@code employeeList()} (system_interfaces.md §4.1, IR-09).
 * OK with the list of employees, or NOT_AVAILABLE, after which the local copy is kept as it is.
 */
public record EmployeeListResult(Status status, List<EmployeeEntry> employees) {

    public enum Status { OK, NOT_AVAILABLE }

    public EmployeeListResult {
        employees = List.copyOf(employees);
    }

    public static EmployeeListResult ok(List<EmployeeEntry> employees) {
        return new EmployeeListResult(Status.OK, employees);
    }

    public static EmployeeListResult notAvailable() {
        return new EmployeeListResult(Status.NOT_AVAILABLE, List.of());
    }
}
