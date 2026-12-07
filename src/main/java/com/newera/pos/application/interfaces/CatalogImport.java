package com.newera.pos.application.interfaces;

/**
 * CatalogImport: answer of the {@code CatalogSource} to {@code importCatalog} (IR-17, DSD startUp):
 * NO_NEW_FILE, VALID (the new catalog and its file), REJECTED (missing or not valid fields) or NOT_AVAILABLE
 * (the file location was not reached in time).
 */
public record CatalogImport(Status status, Catalog catalog, CatalogFileInfo file, String reason) {

    public enum Status { NO_NEW_FILE, VALID, REJECTED, NOT_AVAILABLE }

    public static CatalogImport noNewFile() {
        return new CatalogImport(Status.NO_NEW_FILE, null, null, null);
    }

    public static CatalogImport valid(Catalog catalog, CatalogFileInfo file) {
        return new CatalogImport(Status.VALID, catalog, file, null);
    }

    public static CatalogImport rejected(String reason) {
        return new CatalogImport(Status.REJECTED, null, null, reason);
    }

    public static CatalogImport notAvailable(String reason) {
        return new CatalogImport(Status.NOT_AVAILABLE, null, null, reason);
    }
}
