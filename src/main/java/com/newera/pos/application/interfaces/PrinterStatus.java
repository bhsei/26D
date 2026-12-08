package com.newera.pos.application.interfaces;

/**
 * Answer of the receipt printer (system_interfaces.md §4.2, IR-13): READY (printed), NO_PAPER or ERROR.
 * After NO_PAPER or ERROR the transaction is already saved and the receipt can be reprinted (FR-17).
 */
public enum PrinterStatus {
    READY,
    NO_PAPER,
    ERROR
}
