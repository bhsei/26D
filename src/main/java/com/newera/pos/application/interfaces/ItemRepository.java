package com.newera.pos.application.interfaces;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ProductDescription;
import java.util.List;
import java.util.Optional;

/**
 * ItemRepository: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface ItemRepository {

    Optional<ProductDescription> findProduct(String itemID);

    Optional<Item> findItem(String serialNumber);

    List<FlaggedProduct> listBelowThreshold(int limit, int offset);

    void addLocalHold(String serialNumber, String transactionID);

    void removeLocalHold(String serialNumber);

    List<LocalHold> localHolds();
}
