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

    public ProductDescription(String itemID, String name, Money price, int stockLevel, int reorderThreshold,
                              boolean isRentable, Money rentalFeePerDay, Money deposit) {
        this.itemID = itemID;
        this.name = name;
        this.price = price;
        this.stockLevel = stockLevel;
        this.reorderThreshold = reorderThreshold;
        this.isRentable = isRentable;
        this.rentalFeePerDay = rentalFeePerDay;
        this.deposit = deposit;
    }

    public String getItemID() {
        return itemID;
    }

    public String getName() {
        return name;
    }

    public Money getPrice() {
        return price;
    }

    public int getReorderThreshold() {
        return reorderThreshold;
    }

    public boolean isRentable() {
        return isRentable;
    }

    public int getStockLevel() {
        return stockLevel;
    }

    /** UC2: a returned item that can be sold again goes back to the stock. */
    public void increaseStock(int quantity) {
        stockLevel += quantity;
    }

    /** UC1 Contract 4: the stock goes down by the quantity sold; it may go below zero (FR-19). */
    public void reduceStock(int quantity) {
        stockLevel -= quantity;
    }

    /** FR-14: the product is flagged for reorder when its stock level is below its reorder threshold. */
    public boolean needsReorder() {
        return stockLevel < reorderThreshold;
    }

    public RentalData rentalData() {
        if (!isRentable) {
            throw new IllegalStateException("The product " + itemID + " is not rentable");
        }
        return new RentalData(itemID, name, rentalFeePerDay, deposit);
    }
}
