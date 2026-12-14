package com.newera.pos.application;

import com.newera.pos.application.interfaces.FlaggedProduct;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.StockDifference;
import java.util.List;

/**
 * Answer of {@code listFlaggedProducts} (FR-68, FR-19, BR-09): the products below the reorder threshold, from the local
 * copy, and the products to check for stock, from the store database. When the store database is not available the
 * second part is empty and {@code stockCheckAvailable} is false.
 */
public record FlaggedProducts(List<FlaggedProduct> belowThreshold, List<StockDifference> stockDifferences,
                              boolean stockCheckAvailable, boolean hasMore) {

    public FlaggedProducts {
        belowThreshold = List.copyOf(belowThreshold);
        stockDifferences = List.copyOf(stockDifferences);
    }

    static FlaggedProducts of(List<FlaggedProduct> below, Page<StockDifference> differences) {
        boolean available = differences.status() == Page.Status.OK;
        return new FlaggedProducts(below, differences.items(), available, differences.hasMore());
    }
}
