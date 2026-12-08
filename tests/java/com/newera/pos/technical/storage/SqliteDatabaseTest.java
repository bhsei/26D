package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.StorageException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqliteDatabaseTest {

    @Test
    void createsThe21TablesOfTheLocalDatabase() {
        SqliteDatabase db = SqliteDatabase.inMemory();
        db.createSchema();
        assertEquals(21, LocalTestDb.count(db,
                "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'"));
    }

    @Test
    void createSchemaTwiceKeepsTheDataAndDoesNotFail() {
        SqliteDatabase db = LocalTestDb.withTestData();
        db.createSchema();
        assertEquals(3, LocalTestDb.count(db, "SELECT count(*) FROM product"));
    }

    @Test
    void knowsTheMaximumAgeOfTheEmployeeListAfterTheSchemaIsCreated() {
        assertEquals("24", LocalTestDb.text(LocalTestDb.empty(),
                "SELECT setting_value FROM settings WHERE setting_key = 'employee_list_max_age_hours'"));
    }

    @Test
    void ensureRegisterCreatesTheRegisterAndItsCountersOnlyOnce() {
        SqliteDatabase db = LocalTestDb.empty();
        db.ensureRegister("R01");
        assertEquals(1, LocalTestDb.count(db, "SELECT count(*) FROM register"));
        assertEquals(0, LocalTestDb.count(db, "SELECT transaction_counter FROM register_state WHERE register_id = 'R01'"));
    }

    @Test
    void checksTheForeignKeys() {
        SqliteDatabase db = LocalTestDb.empty();
        assertThrows(StorageException.class, () -> db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT INTO item (serial_number, item_id, status, is_active) VALUES ('X', 'NO-SUCH-PRODUCT', 'AVAILABLE', 1)")));
    }

    @Test
    void aFailedTransactionSavesNothing() {
        SqliteDatabase db = LocalTestDb.empty();
        assertThrows(IllegalStateException.class, () -> db.inTransaction(c -> {
            SqliteDatabase.update(c, "INSERT INTO customer (customer_id) VALUES ('R01-C000001')");
            throw new IllegalStateException("something failed after the insert");
        }));
        assertEquals(0, LocalTestDb.count(db, "SELECT count(*) FROM customer"));
    }

    @Test
    void aTransactionInsideATransactionJoinsIt() {
        SqliteDatabase db = LocalTestDb.empty();
        assertThrows(IllegalStateException.class, () -> db.inTransaction(c -> {
            db.inTransaction(c2 -> SqliteDatabase.update(c2, "INSERT INTO customer (customer_id) VALUES ('R01-C000002')"));
            throw new IllegalStateException("the outer transaction fails");
        }));
        assertEquals(0, LocalTestDb.count(db, "SELECT count(*) FROM customer"));
    }

    @Test
    void refusesAValueThatBreaksACheck() {
        SqliteDatabase db = LocalTestDb.withTestData();
        assertThrows(StorageException.class, () -> db.inTransaction(c -> SqliteDatabase.update(c,
                "UPDATE product SET stock_level = -1 WHERE item_id = 'P-1001'")));
    }

    @Test
    void aMissingScriptIsAStorageException() {
        assertThrows(StorageException.class, () -> LocalTestDb.empty().runScript("/db/no_such_script.sql"));
    }
}
