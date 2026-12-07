package com.newera.pos.domain.store;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Store: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * The store knows its employees (DCD: Store "1" --> "*" Employee).
 */
public class Store {

    private final String name;
    private final Map<String, Employee> employees = new LinkedHashMap<>();

    public Store(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    /** The employee with this ID, or null when the store does not know the employee yet. */
    public Employee findEmployee(String employeeID) {
        return employees.get(employeeID);
    }

    /**
     * The store learns an employee that the HR System (or the local employee list) accepted at the login or at
     * a store manager approval. An employee that is already known is not replaced.
     */
    public Employee addEmployee(Employee employee) {
        return employees.computeIfAbsent(employee.getEmployeeID(), id -> employee);
    }
}
