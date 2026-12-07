package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.EmployeeEntry;
import com.newera.pos.application.interfaces.EmployeeList;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * SqliteEmployeeList: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class SqliteEmployeeList implements EmployeeList {

    @Override
    public Optional<EmployeeEntry> find(String employeeID) {
        throw new UnsupportedOperationException("TODO: SqliteEmployeeList.find");
    }

    @Override
    public Optional<Instant> lastUpdate() {
        throw new UnsupportedOperationException("TODO: SqliteEmployeeList.lastUpdate");
    }

    @Override
    public void replaceAll(List<EmployeeEntry> fromHRSystem) {
        throw new UnsupportedOperationException("TODO: SqliteEmployeeList.replaceAll");
    }

    @Override
    public void setLocallyDisabled(String employeeID, boolean disabled, String managerID) {
        throw new UnsupportedOperationException("TODO: SqliteEmployeeList.setLocallyDisabled");
    }
}
