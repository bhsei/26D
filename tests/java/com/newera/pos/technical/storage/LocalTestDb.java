package com.newera.pos.technical.storage;

/** A local database in memory for the tests of the storage classes: the schema and, when wanted, the test data. */
final class LocalTestDb {

    private LocalTestDb() {
    }

    /** Schema and the test data of one small store: register R01, three products, one open session, one sale, one rental. */
    static SqliteDatabase withTestData() {
        SqliteDatabase db = SqliteDatabase.inMemory();
        db.createSchema();
        db.runScript("/db/test_data_local.sql");
        return db;
    }

    /** Schema only, with the register R01 known. */
    static SqliteDatabase empty() {
        SqliteDatabase db = SqliteDatabase.inMemory();
        db.createSchema();
        db.ensureRegister("R01");
        return db;
    }

    static int count(SqliteDatabase db, String sql, Object... params) {
        return db.inTransaction(c -> SqliteDatabase.query(c, sql, r -> r.getInt(1), params).get(0));
    }

    static String text(SqliteDatabase db, String sql, Object... params) {
        return db.inTransaction(c -> SqliteDatabase.query(c, sql, r -> r.getString(1), params).get(0));
    }
}
