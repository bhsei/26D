package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.FlaggedProduct;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.LocalHold;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ProductDescription;
import java.util.List;
import java.util.Optional;

/**
 * SqliteItemRepository: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class SqliteItemRepository implements ItemRepository {

    @Override
    public Optional<ProductDescription> findProduct(String itemID) {
        throw new UnsupportedOperationException("TODO: SqliteItemRepository.findProduct");
    }

    @Override
    public Optional<Item> findItem(String serialNumber) {
        throw new UnsupportedOperationException("TODO: SqliteItemRepository.findItem");
    }

    @Override
    public List<FlaggedProduct> listBelowThreshold(int limit, int offset) {
        throw new UnsupportedOperationException("TODO: SqliteItemRepository.listBelowThreshold");
    }

    @Override
    public void addLocalHold(String serialNumber, String transactionID) {
        throw new UnsupportedOperationException("TODO: SqliteItemRepository.addLocalHold");
    }

    @Override
    public void removeLocalHold(String serialNumber) {
        throw new UnsupportedOperationException("TODO: SqliteItemRepository.removeLocalHold");
    }

    @Override
    public List<LocalHold> localHolds() {
        throw new UnsupportedOperationException("TODO: SqliteItemRepository.localHolds");
    }
}
