package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * SaleLineItem: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * One line of a sale (Contract 2): the product, the quantity and the unit price at the moment of the sale
 * (DR-03), with the store manager who approved a different price (Contract 31) and the tax of the line (data model §6).
 */
public class SaleLineItem {

    private int quantity;
    private Money unitPrice;
    private int lineNumber;
    private ProductDescription product;
    private Employee priceApprovedBy;
    private Money tax = Money.ZERO;

    /** For the fakes of the tests of the other use cases. */
    protected SaleLineItem() {
    }

    /** Contract 2: the unit price is the price of the product now (dsd_uc1_makeNewSale_enterItem). */
    public SaleLineItem(int lineNumber, ProductDescription product, int quantity) {
        this.lineNumber = lineNumber;
        this.product = product;
        this.quantity = quantity;
        this.unitPrice = product.getPrice();
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public ProductDescription getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public Money getUnitPrice() {
        return unitPrice;
    }

    /** The store manager who approved a price different from the catalog, or null (Contract 31). */
    public Employee getPriceApprovedBy() {
        return priceApprovedBy;
    }

    public Money getTax() {
        return tax;
    }

    /** Information Expert: price x quantity, before tax. */
    public Money getSubtotal() {
        return unitPrice.times(BigDecimal.valueOf(quantity));
    }

    /**
     * UC2: the value of {@code quantity} returned units, at the price and tax paid in this sale (FR-23).
     * The tax of the line is shared out over its units, rounded half up (data model §6).
     */
    public Money refundValue(int quantity) {
        Money lineTotal = getSubtotal().plus(tax);
        BigDecimal share = BigDecimal.valueOf(quantity).divide(BigDecimal.valueOf(this.quantity), 10,
                RoundingMode.HALF_UP);
        return lineTotal.times(share);
    }

    /** Contract 31: a new unit price approved by a store manager; the product price does not change. */
    void overridePrice(Money newPrice, Employee manager) {
        this.unitPrice = newPrice;
        this.priceApprovedBy = manager;
    }

    void setTax(Money tax) {
        this.tax = tax;
    }

    /** Contract 4: the stock of the product goes down by the quantity sold (FR-14). */
    void reduceStock() {
        product.reduceStock(quantity);
    }
}
