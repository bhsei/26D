package com.newera.pos.application.interfaces;

import com.newera.pos.domain.store.EmployeeRole;

/**
 * EmployeeEntry: one employee of the list sent by the HR System (system_interfaces.md §4.1, IR-09, FR-46),
 * saved in the local table {@code employee_copy} (data model). The PIN is never sent in plain text:
 * only its salted hash and the salt (DR-11, NFR-08).
 */
public record EmployeeEntry(String employeeID, String name, EmployeeRole role, boolean active,
                            String pinHash, String pinSalt) {

    @Override
    public String toString() {
        return "EmployeeEntry[employeeID=" + employeeID + ", name=" + name + ", role=" + role + ", active=" + active + "]";
    }
}
