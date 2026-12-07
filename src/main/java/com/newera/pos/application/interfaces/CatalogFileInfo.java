package com.newera.pos.application.interfaces;

import java.time.Instant;

/**
 * CatalogFileInfo: name and date of an imported catalog export file (IR-17). The next start-up imports a file
 * only when its name and date are not the same as those of the last imported one.
 */
public record CatalogFileInfo(String name, Instant date) {
}
