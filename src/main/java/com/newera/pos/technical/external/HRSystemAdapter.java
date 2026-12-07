package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeListResult;
import com.newera.pos.application.interfaces.HRSystem;

/**
 * HRSystemAdapter: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class HRSystemAdapter implements HRSystem {

    @Override
    public EmployeeCheck checkEmployee(String employeeID, String pin) {
        throw new UnsupportedOperationException("TODO: HRSystemAdapter.checkEmployee");
    }

    @Override
    public EmployeeListResult employeeList() {
        throw new UnsupportedOperationException("TODO: HRSystemAdapter.employeeList");
    }
}
