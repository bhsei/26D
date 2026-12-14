package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.StorageException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * SqliteSettingsRepository: the settings of the local copy (table {@code settings}, data model §4.1). The keys read here:
 * {@code default_tax_rate} (required, for example 0.0825), {@code catalog_export_file} (path of the catalog export),
 * {@code catalog_file_name} and {@code catalog_file_date} (the last imported catalog, IR-17) and
 * {@code employee_list_max_age_hours} (default 24) and {@code accounting_warning_hours} (default 1, FR-76). The store manager changes them in the store database
 * ({@code StoreDatabaseSync.changeSetting}); the copy comes down with {@code copyMasterDataDown}.
 */
public class SqliteSettingsRepository implements SettingsRepository {

    private final SqliteDatabase db;

    public SqliteSettingsRepository(SqliteDatabase db) {
        this.db = db;
    }

    @Override
    public Settings current() {
        Map<String, String> values = new HashMap<>();
        db.inTransaction(c -> SqliteDatabase.query(c, "SELECT setting_key, setting_value FROM settings",
                r -> values.put(r.getString("setting_key"), r.getString("setting_value"))));
        String rate = values.get("default_tax_rate");
        if (rate == null) {
            throw new StorageException("The setting default_tax_rate is not set (IR-05)");
        }
        String file = values.get("catalog_export_file");
        String fileName = values.get("catalog_file_name");
        String fileDate = values.get("catalog_file_date");
        String maxAge = values.get("employee_list_max_age_hours");
        String warning = values.get("accounting_warning_hours");
        try {
            return new Settings(new BigDecimal(rate), file == null || file.isBlank() ? null : Path.of(file),
                    fileName == null ? null : new CatalogFileInfo(fileName, fileDate == null ? null : Instant.parse(fileDate)),
                    maxAge == null ? Settings.DEFAULT_MAX_EMPLOYEE_LIST_AGE : Duration.ofHours(Long.parseLong(maxAge)),
                    warning == null ? Settings.DEFAULT_ACCOUNTING_WARNING_AGE : Duration.ofHours(Long.parseLong(warning)));
        } catch (RuntimeException e) {
            throw new StorageException("A setting has a value that cannot be read: " + e.getMessage(), e);
        }
    }
}
