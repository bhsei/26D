package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.ProductDescription;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Sale: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class Sale extends Transaction {

    private boolean isPaid;

    public SaleLineItem addLineItem(ProductDescription pd, int quantity) {
        throw new UnsupportedOperationException("TODO: Sale.addLineItem");
    }

    public SaleLineItem findLine(String itemID) {
        throw new UnsupportedOperationException("TODO: Sale.findLine");
    }

    public boolean isWithinRefundPeriod(LocalDate today) {
        throw new UnsupportedOperationException("TODO: Sale.isWithinRefundPeriod");
    }

    public boolean hasLines() {
        throw new UnsupportedOperationException("TODO: Sale.hasLines");
    }

    public TaxRequest toTaxRequest() {
        throw new UnsupportedOperationException("TODO: Sale.toTaxRequest");
    }

    public void setTax(List<LineTax> taxPerLine) {
        throw new UnsupportedOperationException("TODO: Sale.setTax");
    }

    public void applyDefaultTaxRate(BigDecimal rate) {
        throw new UnsupportedOperationException("TODO: Sale.applyDefaultTaxRate");
    }

    public TotalData complete() {
        throw new UnsupportedOperationException("TODO: Sale.complete");
    }

    public void reduceStock() {
        throw new UnsupportedOperationException("TODO: Sale.reduceStock");
    }
}
