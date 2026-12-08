package com.newera.pos.domain.catalog;

/**
 * Item: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class Item {

    private String serialNumber;
    private ItemStatus status;
    private ProductDescription description;

    public Item(String serialNumber, ItemStatus status, ProductDescription description) {
        this.serialNumber = serialNumber;
        this.status = status;
        this.description = description;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public ItemStatus status() {
        return status;
    }

    /** Contract 28: the item is back; it can be rented again, or it goes to maintenance when damaged. */
    public void markReturned(ItemCondition condition) {
        status = condition == ItemCondition.DAMAGED ? ItemStatus.UNDER_MAINTENANCE : ItemStatus.AVAILABLE;
    }

    /** The item is rented out when the payment of its rental is done (UC3). */
    public void markRented() {
        status = ItemStatus.RENTED;
    }

    public ProductDescription description() {
        return description;
    }
}
