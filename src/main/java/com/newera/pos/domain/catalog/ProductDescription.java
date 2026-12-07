package com.newera.pos.domain.catalog;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.RentalData;

/**
 * ProductDescription: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class ProductDescription {

    private String itemID;
    private String name;
    private Money price;
    private int stockLevel;
    private int reorderThreshold;
    private boolean isRentable;
    private Money rentalFeePerDay;
    private Money deposit;

    public Money getPrice() {
        throw new UnsupportedOperationException("TODO: ProductDescription.getPrice");
    }

    public int getStockLevel() {
        throw new UnsupportedOperationException("TODO: ProductDescription.getStockLevel");
    }

    public void increaseStock(int quantity) {
        throw new UnsupportedOperationException("TODO: ProductDescription.increaseStock");
    }

    public boolean needsReorder() {
        throw new UnsupportedOperationException("TODO: ProductDescription.needsReorder");
    }

    public RentalData rentalData() {
        throw new UnsupportedOperationException("TODO: ProductDescription.rentalData");
    }
}
