package com.newera.pos.application;

import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeEntry;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.HRSystem;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import java.util.Optional;

/**
 * ManagerApproval: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Checks that a person is an active store manager with the right PIN (BR-04, NFR-07). Used by the handlers of
 * UC1, UC2, UC5 and of the manager functions (AD-08): the HR System checks the PIN; when it is not available the
 * local employee list is used (UC4 6c4, IR-09, FR-45).
 * The PIN is only a parameter of the check: it is never stored, logged or returned (NFR-08).
 */
public class ManagerApproval {

    private final HRSystem hr;
    private final EmployeeList employees;
    private final Store store;

    public ManagerApproval(HRSystem hr, EmployeeList employees, Store store) {
        this.hr = hr;
        this.employees = employees;
        this.store = store;
    }

    public ApprovalResult check(String managerID, String pin) {
        EmployeeCheck answer = hr.checkEmployee(managerID, pin);
        String name;
        switch (answer.status()) {
            case VALID -> {
                // the HR System answered: the role it gives decides
                if (answer.role() != EmployeeRole.STORE_MANAGER) {
                    return ApprovalResult.refused();
                }
                name = answer.name();
            }
            case NOT_AVAILABLE -> {
                // HR System not available: the local employee list, with the salted hash of the PIN
                Optional<EmployeeEntry> entry = employees.find(managerID);
                if (entry.isEmpty() || !entry.get().isActiveStoreManager() || !entry.get().pinMatches(pin)) {
                    return ApprovalResult.refused();
                }
                name = entry.get().name();
            }
            default -> {
                // INVALID: not found, not active or wrong PIN
                return ApprovalResult.refused();
            }
        }
        return ApprovalResult.ok(knownEmployee(managerID, name));
    }

    /** The store manager as an Employee of the store; the store learns the employee on the first approval. */
    private Employee knownEmployee(String managerID, String name) {
        Employee known = store.findEmployee(managerID);
        if (known != null) {
            return known;
        }
        return store.addEmployee(new Employee(managerID, name, EmployeeRole.STORE_MANAGER, true));
    }
}
