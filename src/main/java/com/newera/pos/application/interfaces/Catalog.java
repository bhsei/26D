package com.newera.pos.application.interfaces;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ProductDescription;
import java.util.List;

/**
 * Catalog: the content of a valid catalog export file of the back-office system (IR-17): the products and the rentable
 * items. {@code StoreDatabaseSync.writeCatalog} writes it to the store database in one database transaction.
 * A product or an item that is not in the file any more is marked as not active, never deleted (DR-16).
 */
public final class Catalog {

    private final List<ProductDescription> products;
    private final List<Item> items;

    /** An empty catalog (for the fakes of the tests). */
    public Catalog() {
        this(List.of(), List.of());
    }

    public Catalog(List<ProductDescription> products, List<Item> items) {
        this.products = List.copyOf(products);
        this.items = List.copyOf(items);
    }

    public List<ProductDescription> products() {
        return products;
    }

    /** The rentable items, each with its product and its status (AVAILABLE or UNDER_MAINTENANCE). */
    public List<Item> items() {
        return items;
    }
}
