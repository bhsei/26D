package com.newera.pos.domain.catalog;

import com.newera.pos.application.interfaces.ItemRepository;
import java.util.Optional;

/**
 * ProductCatalog: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * The products are read from the local copy of the catalog through the ItemRepository (Indirection, DC-02); no
 * external system is called (NFR-01, dsd_uc1_makeNewSale_enterItem).
 */
public class ProductCatalog {

    private ItemRepository items;

    public ProductCatalog(ItemRepository items) {
        this.items = items;
    }

    /** For the fakes of the tests. */
    protected ProductCatalog() {
    }

    /** Contract 2: the product with this item ID, or empty for an unknown item (4a). */
    public Optional<ProductDescription> getProduct(String itemID) {
        return items.findProduct(itemID);
    }

    public boolean isAvailable() {
        throw new UnsupportedOperationException("TODO: ProductCatalog.isAvailable");
    }
}
