package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.EmployeeEntry;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.domain.store.EmployeeRole;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * SqliteEmployeeList: the local copy of the employee list for the login when the HR System does not answer (IR-08,
 * UC4 6c; table {@code employee_copy}). The PIN is kept only as a salted hash (DR-11, NFR-08). The time of the last
 * copy is {@code register_state.employee_list_updated_at}; the login is refused when it is older than the setting
 * {@code employee_list_max_age_hours} (Contract 17).
 */
public class SqliteEmployeeList implements EmployeeList {

    private final SqliteDatabase db;
    private final String registerID;

    public SqliteEmployeeList(SqliteDatabase db, String registerID) {
        this.db = db;
        this.registerID = registerID;
    }

    @Override
    public Optional<EmployeeEntry> find(String employeeID) {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT employee_id, name, role, is_active, pin_hash, pin_salt FROM employee_copy WHERE employee_id = ?",
                r -> new EmployeeEntry(r.getString("employee_id"), r.getString("name"),
                        EmployeeRole.valueOf(r.getString("role")), r.getInt("is_active") == 1, r.getString("pin_hash"),
                        r.getString("pin_salt")),
                employeeID).stream().findFirst());
    }

    @Override
    public Optional<Instant> lastUpdate() {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT employee_list_updated_at FROM register_state WHERE register_id = ?",
                r -> SqliteDatabase.instant(r, "employee_list_updated_at"), registerID).stream()
                .filter(t -> t != null).findFirst());
    }

    @Override
    public void replaceAll(List<EmployeeEntry> fromHRSystem) {
        Instant now = Instant.now();
        db.inTransaction(c -> {
            SqliteDatabase.update(c, "DELETE FROM employee_copy");
            for (EmployeeEntry e : fromHRSystem) {
                SqliteDatabase.update(c,
                        "INSERT INTO employee_copy (employee_id, name, role, is_active, pin_hash, pin_salt, updated_at)"
                                + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                        e.employeeID(), e.name(), e.role().name(), e.active(), e.pinHash() == null ? "" : e.pinHash(),
                        e.pinSalt() == null ? "" : e.pinSalt(), now);
            }
            SqliteDatabase.update(c, "UPDATE register_state SET employee_list_updated_at = ? WHERE register_id = ?", now,
                    registerID);
            return null;
        });
    }

    @Override
    public void setLocallyDisabled(String employeeID, boolean disabled, String managerID) {
        db.inTransaction(c -> {
            int rows = SqliteDatabase.update(c, "UPDATE employee_copy SET is_active = ?, updated_at = ? WHERE employee_id = ?",
                    !disabled, Instant.now(), employeeID);
            if (rows == 0) {
                throw new IllegalArgumentException("Unknown employee " + employeeID);
            }
            return null;
        });
    }
}
