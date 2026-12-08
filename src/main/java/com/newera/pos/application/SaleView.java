package com.newera.pos.application;

import com.newera.pos.domain.payments.TenderType;
import java.util.List;

/**
 * Answer of findSale (Contract 6): the lines of the sale with the quantity bought and the quantity already returned,
 * and the tender of the sale (200 of the API).
 * NOT_FOUND (404), TOO_OLD (409, older than 30 days, BR-07) and SALE_NOT_AVAILABLE (409 "Try again later": the sale
 * is from another register and the store database does not answer, review #70 E-2) have no lines.
 */
public record SaleView(Status status, String receiptNumber, TenderType tender, List<Line> lines) {

    public enum Status { FOUND, NOT_FOUND, TOO_OLD, SALE_NOT_AVAILABLE }

    /** One line of the sale. quantityReturned is what was returned at this register and at the other registers. */
    public record Line(int lineNumber, String itemID, String description, int quantityBought, int quantityReturned) {

        public int quantityLeft() {
            return quantityBought - quantityReturned;
        }
    }

    public SaleView {
        lines = List.copyOf(lines);
    }

    public static SaleView found(String receiptNumber, TenderType tender, List<Line> lines) {
        return new SaleView(Status.FOUND, receiptNumber, tender, lines);
    }

    public static SaleView rejected(Status status) {
        return new SaleView(status, null, null, List.of());
    }

    public boolean isFound() {
        return status == Status.FOUND;
    }
}
