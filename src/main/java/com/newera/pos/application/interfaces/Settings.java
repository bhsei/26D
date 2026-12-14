package com.newera.pos.application.interfaces;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;

/**
 * Settings of the store (data model, table settings), as far as the use cases need them today.
 *
 * @param defaultTaxRate     used when the Tax Calculator is not available (IR-05)
 * @param exportFile         location of the catalog export file (IR-17, DSD startUp); null when not set
 * @param lastCatalogFile    name and date of the last imported catalog file; null when none was imported
 * @param maxEmployeeListAge maximum age of the local employee list for an offline login (Contract 17, E-6);
 *                           proposed 24 hours
 * @param accountingWarningAge a record that waits longer than this for the Accounting System gives the warning of
 *                           getAccountingQueueStatus (FR-76); 1 hour unless the store manager changes it
 */
public record Settings(BigDecimal defaultTaxRate, Path exportFile, CatalogFileInfo lastCatalogFile,
                       Duration maxEmployeeListAge, Duration accountingWarningAge) {

    /** The proposed maximum age of the local employee list (Contract 17). */
    public static final Duration DEFAULT_MAX_EMPLOYEE_LIST_AGE = Duration.ofHours(24);

    /** The proposed warning age of the Accounting queue (FR-76). */
    public static final Duration DEFAULT_ACCOUNTING_WARNING_AGE = Duration.ofHours(1);

    /** Settings with the default warning age of the Accounting queue. */
    public Settings(BigDecimal defaultTaxRate, Path exportFile, CatalogFileInfo lastCatalogFile, Duration maxEmployeeListAge) {
        this(defaultTaxRate, exportFile, lastCatalogFile, maxEmployeeListAge, DEFAULT_ACCOUNTING_WARNING_AGE);
    }

    /** Settings with only the default tax rate (as used by the tests of UC3); the other settings get their defaults. */
    public Settings(BigDecimal defaultTaxRate) {
        this(defaultTaxRate, null, null, DEFAULT_MAX_EMPLOYEE_LIST_AGE, DEFAULT_ACCOUNTING_WARNING_AGE);
    }
}
