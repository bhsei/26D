package com.newera.pos.application.interfaces;

/**
 * HRSystem: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface HRSystem {

    EmployeeCheck checkEmployee(String employeeID, String pin);

    EmployeeListResult employeeList();
}
