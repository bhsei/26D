package com.newera.pos.application;

import java.time.Instant;
import java.util.List;

/**
 * SystemStatus: answer of {@code getSystemStatus()} (system_interfaces.md §3.8, NFR-15, FR-76).
 *
 * @param externalSystems     Payment Service, Tax Calculator, Accounting System and HR System, in this order
 * @param defaultTaxRateInUse true when the Tax Calculator is NOT_AVAILABLE, so the default tax rate is used (IR-05)
 * @param storeDatabase       the store database: reachable or not, and the time of the last synchronisation
 * @param accountingWarning   true when the oldest record of the Accounting queue has waited longer than the limit
 *                            (FR-76); the numbers are only for the store manager
 */
public record SystemStatus(List<External> externalSystems, boolean defaultTaxRateInUse, Store storeDatabase,
                           boolean accountingWarning) {

    /** AVAILABLE, NOT_AVAILABLE, or UNKNOWN: no call since the start-up, or the last one is older than 5 minutes. */
    public enum Availability { AVAILABLE, NOT_AVAILABLE, UNKNOWN }

    /** An external system with the time of its last call (null when UNKNOWN because there was no call). */
    public record External(String name, Availability status, Instant lastCall) { }

    /** The store database with the time of the last call that reached it (null when none did). */
    public record Store(Availability status, Instant lastSync) { }

    public SystemStatus {
        externalSystems = List.copyOf(externalSystems);
    }
}
