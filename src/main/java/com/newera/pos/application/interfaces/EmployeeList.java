package com.newera.pos.application.interfaces;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * EmployeeList: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface EmployeeList {

    Optional<EmployeeEntry> find(String employeeID);

    Optional<Instant> lastUpdate();

    void replaceAll(List<EmployeeEntry> fromHRSystem);

    void setLocallyDisabled(String employeeID, boolean disabled, String managerID);
}
