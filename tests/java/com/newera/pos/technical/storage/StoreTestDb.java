package com.newera.pos.technical.storage;

import org.junit.jupiter.api.Assumptions;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * A store database (PostgreSQL) for the tests of {@link JdbcStoreDatabaseSync}. The tests need a PostgreSQL server;
 * when none is set up they are skipped, so {@code mvn test} works without it (see {@code src/main/resources/db/README.md}).
 *
 * <p>Set these environment variables to run them: {@code POS_TEST_PG_URL} (the JDBC URL of an empty database whose name
 * has "test" in it, because the tests drop and create its tables), {@code POS_TEST_PG_USER} and {@code POS_TEST_PG_PASSWORD}
 * (the owner of that database). The register connects as the user {@code pos_register} that {@code store_permissions.sql}
 * creates (password in {@code POS_TEST_PG_REGISTER_PASSWORD}, empty by default), so the tests also show that the
 * permissions of the register are enough for what the class does.
 */
final class StoreTestDb {

    private StoreTestDb() {
    }

    private static String url() {
        return System.getenv("POS_TEST_PG_URL");
    }

    private static Connection connect(String user, String password) throws SQLException {
        Properties p = new Properties();
        p.setProperty("user", user);
        if (password != null) {
            p.setProperty("password", password);
        }
        return DriverManager.getConnection(url(), p);
    }

    private static Connection owner() throws SQLException {
        String user = System.getenv("POS_TEST_PG_USER");
        return connect(user == null ? "postgres" : user, System.getenv("POS_TEST_PG_PASSWORD"));
    }

    /** The register user: it is what the application uses. */
    static JdbcStoreDatabaseSync.ConnectionSource registerConnections() {
        return () -> connect("pos_register", System.getenv("POS_TEST_PG_REGISTER_PASSWORD"));
    }

    /** Skips the test when there is no test database; otherwise gives a new store database with the test data. */
    static void reset() {
        Assumptions.assumeTrue(url() != null, "POS_TEST_PG_URL is not set: the tests of the store database are skipped");
        Assumptions.assumeTrue(url().toLowerCase().contains("test"), "The name of the test database must have 'test' in it");
        try (Connection c = owner(); Statement s = c.createStatement()) {
            s.execute("DROP SCHEMA IF EXISTS public CASCADE");
            s.execute("CREATE SCHEMA public");
            for (String script : new String[] {"/db/store_schema.sql", "/db/store_permissions.sql", "/db/test_data_store.sql"}) {
                s.execute(script(script));
            }
        } catch (SQLException e) {
            Assumptions.abort("The test database cannot be set up: " + e.getMessage());
        }
    }

    private static String script(String resource) {
        try (InputStream in = StoreTestDb.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("The script " + resource + " is not on the class path");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A statement as the owner of the database (to prepare a situation the tests need). */
    static void exec(String sql) {
        try (Connection c = owner(); Statement s = c.createStatement()) {
            s.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    static int count(String sql, Object... params) {
        return query(sql, params, r -> r.getInt(1));
    }

    static String text(String sql, Object... params) {
        return query(sql, params, r -> r.getString(1));
    }

    private interface Mapper<T> {
        T map(ResultSet r) throws SQLException;
    }

    private static <T> T query(String sql, Object[] params, Mapper<T> mapper) {
        try (Connection c = owner(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet r = ps.executeQuery()) {
                if (!r.next()) {
                    throw new IllegalStateException("No row for: " + sql);
                }
                return mapper.map(r);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
