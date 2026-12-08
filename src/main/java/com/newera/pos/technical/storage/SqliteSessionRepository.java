package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.SessionRepository;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import java.time.Instant;
import java.util.Optional;

/**
 * SqliteSessionRepository: the cashier sessions of this register in the local database (table
 * {@code cashier_session}). Every {@code open} and {@code close} also queues the session in {@code store_sync_list}
 * (kind SESSION), so it goes to the store database before the transactions that refer to it (AD-05).
 * {@code findOpen} gives a session without end time: after a crash it is the interrupted session (UC4 ext. 2a).
 */
public class SqliteSessionRepository implements SessionRepository {

    private final SqliteDatabase db;
    private final String registerID;

    public SqliteSessionRepository(SqliteDatabase db, String registerID) {
        this.db = db;
        this.registerID = registerID;
    }

    @Override
    public void open(CashierSession s) {
        db.inTransaction(c -> {
            SqliteDatabase.update(c,
                    "INSERT INTO cashier_session (session_id, register_id, employee_id, start_time, opening_cash_cents,"
                            + " to_review, is_interrupted) VALUES (?, ?, ?, ?, ?, 0, 0)",
                    s.getSessionID(), registerID, s.getCashier().getEmployeeID(), s.getStartTime(), s.getOpeningCash());
            queueForStore(c, s.getSessionID());
            return null;
        });
    }

    @Override
    public void close(CashierSession s) {
        db.inTransaction(c -> {
            int rows = SqliteDatabase.update(c,
                    "UPDATE cashier_session SET end_time = ?, closing_cash_cents = ?, difference_cents = ?, to_review = ?,"
                            + " is_interrupted = ?, reviewed_by = ?, reviewed_at = ?, review_reason = ? WHERE session_id = ?",
                    s.getEndTime(), s.getClosingCash(), s.getDifference(), s.isToReview(), s.isInterrupted(),
                    s.getReviewedBy() == null ? null : s.getReviewedBy().getEmployeeID(), s.getReviewedAt(),
                    s.getReviewReason(), s.getSessionID());
            if (rows == 0) {
                throw new IllegalStateException("The session " + s.getSessionID() + " was never opened");
            }
            queueForStore(c, s.getSessionID());
            return null;
        });
    }

    @Override
    public Optional<CashierSession> findOpen() {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT s.session_id, s.employee_id, s.start_time, s.opening_cash_cents, e.name, e.role, e.is_active"
                        + " FROM cashier_session s LEFT JOIN employee_copy e ON e.employee_id = s.employee_id"
                        + " WHERE s.register_id = ? AND s.end_time IS NULL ORDER BY s.start_time DESC LIMIT 1",
                r -> {
                    String name = r.getString("name");
                    Employee cashier = name == null
                            ? new Employee(r.getString("employee_id"), r.getString("employee_id"), EmployeeRole.CASHIER, true)
                            : new Employee(r.getString("employee_id"), name, EmployeeRole.valueOf(r.getString("role")),
                                    r.getInt("is_active") == 1);
                    return new CashierSession(r.getString("session_id"), cashier, SqliteDatabase.instant(r, "start_time"),
                            SqliteDatabase.money(r, "opening_cash_cents"));
                }, registerID).stream().findFirst());
    }

    private static void queueForStore(java.sql.Connection c, String sessionID) throws java.sql.SQLException {
        SqliteDatabase.update(c, "INSERT INTO store_sync_list (kind, record_id, queued_at) VALUES ('SESSION', ?, ?)",
                sessionID, Instant.now());
    }
}
