package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.QueuedRecord;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.RecordStatus;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * SqliteAccountingQueue: the queue of the Accounting System in the local database (AD-06; tables
 * {@code accounting_queue} and {@code accounting_correction}). The order is the sequence number. A record leaves the
 * queue only after RECEIVED. A refused record stays first with the status REJECTED and blocks the others (IR-07)
 * until a store manager corrects it and sends it again; the old payload is kept in {@code accounting_correction}.
 */
public class SqliteAccountingQueue implements AccountingQueue {

    private final SqliteDatabase db;

    public SqliteAccountingQueue(SqliteDatabase db) {
        this.db = db;
    }

    @Override
    public void add(AccountingRecord record) {
        db.inTransaction(c -> {
            insert(c, record);
            return null;
        });
    }

    /** Inserts the record in the given connection, so that {@code saveCompleted} can do it in its own database transaction. */
    static void insert(Connection c, AccountingRecord record) throws SQLException {
        Instant now = Instant.now();
        record.setQueuedAt(now);
        SqliteDatabase.update(c,
                "INSERT INTO accounting_queue (transaction_id, payload, queued_at, attempts, status) VALUES (?, ?, ?, 0, 'WAITING')",
                record.getTransactionID(), AccountingPayload.toJson(record), now);
    }

    @Override
    public Optional<QueuedRecord> takeFirst() {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT seq, payload, attempts, last_attempt_at, status, rejected_reason FROM accounting_queue"
                        + " ORDER BY seq LIMIT 1",
                r -> {
                    AccountingRecord record = AccountingPayload.fromJson(r.getString("payload"));
                    RecordStatus status = RecordStatus.valueOf(r.getString("status"));
                    if (status == RecordStatus.REJECTED) {
                        record.markRejected();
                    }
                    return new QueuedRecord(r.getLong("seq"), record, r.getInt("attempts"),
                            SqliteDatabase.instant(r, "last_attempt_at"), status, r.getString("rejected_reason"));
                }).stream().findFirst());
    }

    @Override
    public void delete(long seq) {
        db.inTransaction(c -> SqliteDatabase.update(c, "DELETE FROM accounting_queue WHERE seq = ?", seq));
    }

    @Override
    public void markFailedAttempt(long seq, String rejectedReason) {
        db.inTransaction(c -> {
            int rows = rejectedReason == null
                    ? SqliteDatabase.update(c, "UPDATE accounting_queue SET attempts = attempts + 1, last_attempt_at = ? WHERE seq = ?",
                            Instant.now(), seq)
                    : SqliteDatabase.update(c,
                            "UPDATE accounting_queue SET attempts = attempts + 1, last_attempt_at = ?, status = 'REJECTED',"
                                    + " rejected_reason = ? WHERE seq = ?",
                            Instant.now(), rejectedReason, seq);
            if (rows == 0) {
                throw new IllegalArgumentException("No record with the sequence number " + seq + " in the queue");
            }
            return null;
        });
    }

    @Override
    public void resend(String transactionID, String managerID, String reason) {
        db.inTransaction(c -> {
            List<String[]> first = SqliteDatabase.query(c,
                    "SELECT transaction_id, payload, rejected_reason, status FROM accounting_queue ORDER BY seq LIMIT 1",
                    r -> new String[] {r.getString("transaction_id"), r.getString("payload"), r.getString("rejected_reason"),
                            r.getString("status")});
            if (first.isEmpty() || !first.get(0)[0].equals(transactionID) || !"REJECTED".equals(first.get(0)[3])) {
                throw new IllegalStateException("The record " + transactionID + " is not the refused first record of the queue");
            }
            String[] row = first.get(0);
            SqliteDatabase.update(c,
                    "INSERT INTO accounting_correction (transaction_id, old_payload, rejected_reason, corrected_by, reason, corrected_at)"
                            + " VALUES (?, ?, ?, ?, ?, ?)",
                    transactionID, row[1], row[2] == null ? "" : row[2], managerID, reason, Instant.now());
            SqliteDatabase.update(c,
                    "UPDATE accounting_queue SET status = 'WAITING', rejected_reason = NULL, attempts = 0, last_attempt_at = NULL"
                            + " WHERE transaction_id = ?",
                    transactionID);
            return null;
        });
    }

    @Override
    public QueueStatus status() {
        return db.inTransaction(c -> {
            int count = SqliteDatabase.query(c, "SELECT count(*) AS n FROM accounting_queue", r -> r.getInt("n")).get(0);
            List<QueueStatus> first = SqliteDatabase.query(c,
                    "SELECT transaction_id, queued_at, status, rejected_reason FROM accounting_queue ORDER BY seq LIMIT 1",
                    r -> new QueueStatus(count, SqliteDatabase.instant(r, "queued_at"), "REJECTED".equals(r.getString("status")),
                            r.getString("rejected_reason"), r.getString("transaction_id")));
            return first.isEmpty() ? new QueueStatus(0, null, false, null, null) : first.get(0);
        });
    }
}
