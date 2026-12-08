package com.newera.pos.application;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;

/**
 * Answer of enterReturnItem (Contract 7, design sequence diagram enterReturnItem).
 * ADDED: the line, its refund value, the refund total of the return and the tender of the sale (201 of the API).
 * NOT_IN_SALE and QUANTITY_TOO_LARGE (with the quantity left to return) are 409 of the API: no line was added.
 */
public record ReturnLineResult(Status status, int lineNumber, String description, int quantity,
                               ItemCondition condition, Money refundValue, Money refundTotal,
                               TenderType tender, int quantityLeft) {

    public enum Status { ADDED, NOT_IN_SALE, QUANTITY_TOO_LARGE }

    public static ReturnLineResult added(int lineNumber, String description, int quantity, ItemCondition condition,
                                         Money refundValue, Money refundTotal, TenderType tender) {
        return new ReturnLineResult(Status.ADDED, lineNumber, description, quantity, condition, refundValue,
                refundTotal, tender, 0);
    }

    public static ReturnLineResult notInSale() {
        return new ReturnLineResult(Status.NOT_IN_SALE, 0, null, 0, null, null, null, null, 0);
    }

    public static ReturnLineResult quantityTooLarge(int quantityLeft) {
        return new ReturnLineResult(Status.QUANTITY_TOO_LARGE, 0, null, 0, null, null, null, null, quantityLeft);
    }

    public boolean isOk() {
        return status == Status.ADDED;
    }
}
