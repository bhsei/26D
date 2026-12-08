package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.domain.shared.Money;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * SqliteDatabase: the local database of one register (AD-05, data model v1.1, {@code db/local_schema.sql}).
 * One connection, because one register writes to its own file; every call that uses it is synchronized.
 * The repositories of the package use {@link #inTransaction} so that what belongs together is saved together
 * (for example a transaction and its Accounting record, AD-06). Timestamps are ISO-8601 UTC text, booleans 0/1,
 * money whole cents (DR-17).
 */
public final class SqliteDatabase implements AutoCloseable {

    /** One piece of work on the connection. */
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    /** Turns the current row of a result into an object. */
    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    private final Connection connection;
    private boolean inTransaction;

    private SqliteDatabase(String url) {
        try {
            connection = DriverManager.getConnection(url);
            try (Statement s = connection.createStatement()) {
                s.execute("PRAGMA foreign_keys = ON");
                s.execute("PRAGMA busy_timeout = 5000");
            }
        } catch (SQLException e) {
            throw new StorageException("The local database cannot be opened: " + e.getMessage(), e);
        }
    }

    /** Opens (and creates, when it is not there) the database file of the register. */
    public static SqliteDatabase open(Path file) {
        return new SqliteDatabase("jdbc:sqlite:" + file.toAbsolutePath());
    }

    /** A database in memory, lost when it is closed: for the tests. */
    public static SqliteDatabase inMemory() {
        return new SqliteDatabase("jdbc:sqlite::memory:");
    }

    /** Creates the 21 tables of the local database when they are not there yet (data model v1.1). */
    public synchronized void createSchema() {
        inTransaction(c -> {
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'pos_transaction'")) {
                if (r.next() && r.getInt(1) > 0) {
                    return null;
                }
            }
            runScript(c, "/db/local_schema.sql");
            return null;
        });
    }

    /** Loads a SQL script of the class path (for example the test data). */
    public synchronized void runScript(String resource) {
        inTransaction(c -> {
            runScript(c, resource);
            return null;
        });
    }

    private static void runScript(Connection c, String resource) throws SQLException {
        String text;
        try (InputStream in = SqliteDatabase.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new StorageException("The script " + resource + " is not on the class path");
            }
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("The script " + resource + " cannot be read", e);
        }
        StringBuilder withoutComments = new StringBuilder();
        for (String line : text.split("\n")) {
            if (!line.trim().startsWith("--")) {
                withoutComments.append(line).append('\n');
            }
        }
        for (String statement : withoutComments.toString().split(";\\s*\n")) {
            if (!statement.isBlank()) {
                try (Statement s = c.createStatement()) {
                    s.execute(statement);
                }
            }
        }
    }

    /** Makes sure the register is known: its row in {@code register} and its counters in {@code register_state}. */
    public void ensureRegister(String registerID) {
        inTransaction(c -> {
            update(c, "INSERT OR IGNORE INTO register (register_id) VALUES (?)", registerID);
            update(c, "INSERT OR IGNORE INTO register_state (register_id, transaction_counter, customer_counter) VALUES (?, 0, 0)",
                    registerID);
            return null;
        });
    }

    /** Runs the work in one database transaction: everything is saved, or nothing (rollback on any exception). */
    public synchronized <T> T inTransaction(SqlWork<T> work) {
        if (inTransaction) {
            return run(work);
        }
        inTransaction = true;
        try {
            connection.setAutoCommit(false);
            T result = run(work);
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            try {
                connection.rollback();
            } catch (SQLException rollbackFailed) {
                e.addSuppressed(rollbackFailed);
            }
            if (e instanceof StorageException se) {
                throw se;
            }
            if (e instanceof RuntimeException re) {
                throw re;
            }
            throw new StorageException("The local database failed: " + e.getMessage(), e);
        } finally {
            inTransaction = false;
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // the connection is closed or broken: the next call reports it
            }
        }
    }

    private <T> T run(SqlWork<T> work) {
        try {
            return work.run(connection);
        } catch (SQLException e) {
            throw new StorageException("The local database failed: " + e.getMessage(), e);
        }
    }

    // ---- small helpers for the repositories ----

    /** INSERT, UPDATE or DELETE; returns the number of rows changed. */
    public static int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    /** SELECT; the rows turned into objects by the mapper. */
    public static <T> List<T> query(Connection c, String sql, RowMapper<T> mapper, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
                return rows;
            }
        }
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p instanceof Boolean b) {
                ps.setInt(i + 1, b ? 1 : 0);
            } else if (p instanceof Instant t) {
                ps.setString(i + 1, t.toString());
            } else if (p instanceof Money m) {
                ps.setLong(i + 1, m.cents());
            } else {
                ps.setObject(i + 1, p);
            }
        }
    }

    /**
     * Reads a timestamp column; null when the column is empty. SQLite keeps ISO-8601 text; PostgreSQL gives a
     * {@code timestamptz}, so the same code reads the local and the store database.
     */
    public static Instant instant(ResultSet r, String column) throws SQLException {
        Object value = r.getObject(column);
        if (value == null) {
            return null;
        }
        if (value instanceof java.sql.Timestamp t) {
            return t.toInstant();
        }
        if (value instanceof java.time.OffsetDateTime t) {
            return t.toInstant();
        }
        return Instant.parse(value.toString());
    }

    /** Reads a money column; null when the column is empty. */
    public static Money money(ResultSet r, String column) throws SQLException {
        long cents = r.getLong(column);
        return r.wasNull() ? null : Money.ofCents(cents);
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new StorageException("The local database cannot be closed: " + e.getMessage(), e);
        }
    }
}
