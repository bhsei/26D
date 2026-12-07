package com.newera.pos.domain.store;

/**
 * Employee: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * An employee of the store: a cashier or a store manager. The PIN is not part of this class: the HR System
 * checks it, and the local employee list keeps only a salted hash (DR-11, NFR-08).
 */
public class Employee {

    private final String employeeID;
    private final String name;
    private final EmployeeRole role;
    private final boolean isActive;

    public Employee(String employeeID, String name, EmployeeRole role, boolean isActive) {
        this.employeeID = employeeID;
        this.name = name;
        this.role = role;
        this.isActive = isActive;
    }

    public String getEmployeeID() {
        return employeeID;
    }

    public String getName() {
        return name;
    }

    public EmployeeRole getRole() {
        return role;
    }

    public boolean isActive() {
        return isActive;
    }

    /** True for an active cashier (the only role that can log in, UC4 6a). */
    public boolean isCashier() {
        return isActive && role == EmployeeRole.CASHIER;
    }

    /** True for an active store manager (the only role that can approve, BR-04). */
    public boolean isStoreManager() {
        return isActive && role == EmployeeRole.STORE_MANAGER;
    }
}
