package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.StorageException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqliteSettingsRepositoryTest {

    private static void set(SqliteDatabase db, String key, String value) {
        db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT OR REPLACE INTO settings (setting_key, setting_value, updated_at) VALUES (?, ?, '2026-12-03T07:00:00Z')",
                key, value));
    }

    @Test
    void readsTheDefaultTaxRateAndTheDefaultMaximumAgeOfTheEmployeeList() {
        SqliteDatabase db = LocalTestDb.empty();
        set(db, "default_tax_rate", "0.0825");
        Settings s = new SqliteSettingsRepository(db).current();
        assertEquals(new BigDecimal("0.0825"), s.defaultTaxRate());
        assertEquals(Duration.ofHours(24), s.maxEmployeeListAge());
        assertNull(s.exportFile());
        assertNull(s.lastCatalogFile());
    }

    @Test
    void readsTheMaximumAgeSetByTheStoreManager() {
        SqliteDatabase db = LocalTestDb.empty();
        set(db, "default_tax_rate", "0.07");
        set(db, "employee_list_max_age_hours", "12");
        assertEquals(Duration.ofHours(12), new SqliteSettingsRepository(db).current().maxEmployeeListAge());
    }

    @Test
    void theWarningAgeOfTheAccountingQueueIsOneHourUnlessTheStoreManagerChangesIt() {
        SqliteDatabase db = LocalTestDb.empty();
        set(db, "default_tax_rate", "0.07");
        assertEquals(Duration.ofHours(1), new SqliteSettingsRepository(db).current().accountingWarningAge());
        set(db, "accounting_warning_hours", "3");
        assertEquals(Duration.ofHours(3), new SqliteSettingsRepository(db).current().accountingWarningAge());
    }

    @Test
    void readsTheCatalogExportFileAndTheLastImportedCatalog() {
        SqliteDatabase db = LocalTestDb.empty();
        set(db, "default_tax_rate", "0.07");
        set(db, "catalog_export_file", "catalog/export.csv");
        set(db, "catalog_file_name", "export.csv");
        set(db, "catalog_file_date", "2026-12-01T06:00:00Z");
        Settings s = new SqliteSettingsRepository(db).current();
        assertEquals(Path.of("catalog/export.csv"), s.exportFile());
        assertEquals(new CatalogFileInfo("export.csv", Instant.parse("2026-12-01T06:00:00Z")), s.lastCatalogFile());
    }

    @Test
    void withoutADefaultTaxRateTheSettingsCannotBeRead() {
        assertThrows(StorageException.class, () -> new SqliteSettingsRepository(LocalTestDb.empty()).current());
    }

    @Test
    void aValueThatIsNotANumberIsAStorageException() {
        SqliteDatabase db = LocalTestDb.empty();
        set(db, "default_tax_rate", "eight percent");
        assertThrows(StorageException.class, () -> new SqliteSettingsRepository(db).current());
    }
}
