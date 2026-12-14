package com.newera.pos.application;

/**
 * Answer of {@code importCatalog} (IR-17): the number of products imported, or why nothing was imported. In every case
 * except IMPORTED the previous catalog is kept.
 *
 * @param status   IMPORTED; NO_NEW_FILE (same name and date as the last import); REJECTED (fields missing or not valid,
 *                 in {@code reason}); FILE_NOT_AVAILABLE (the file cannot be reached); STORE_NOT_AVAILABLE (409)
 * @param products number of products of the file when IMPORTED
 * @param reason   the missing or invalid fields, or the problem with the file; null otherwise
 */
public record CatalogImportResult(Status status, int products, String reason) {

    public enum Status { IMPORTED, NO_NEW_FILE, REJECTED, FILE_NOT_AVAILABLE, STORE_NOT_AVAILABLE }

    static CatalogImportResult of(Status status) {
        return new CatalogImportResult(status, 0, null);
    }

    static CatalogImportResult of(Status status, String reason) {
        return new CatalogImportResult(status, 0, reason);
    }
}
