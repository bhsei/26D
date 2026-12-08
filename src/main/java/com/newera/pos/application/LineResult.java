package com.newera.pos.application;

import com.newera.pos.domain.shared.Money;

/**
 * LineResult: answer of {@code enterItem} and {@code overridePrice} (Contracts 2 and 31, system_interfaces.md §3.2):
 * line number, description, unit price, line subtotal, running subtotal, and the warning when the stock level falls
 * below zero (11c, FR-19). UNKNOWN_ITEM is answered with 404, NOT_APPROVED with 403.
 */
public record LineResult(Status status, int lineNumber, String description, Money unitPrice, Money lineSubtotal,
                         Money subtotal, boolean stockBelowZero) {

    public enum Status { ADDED, PRICE_CHANGED, UNKNOWN_ITEM, NOT_APPROVED }

    public static LineResult added(int lineNumber, String description, Money unitPrice, Money lineSubtotal,
                                   Money subtotal, boolean stockBelowZero) {
        return new LineResult(Status.ADDED, lineNumber, description, unitPrice, lineSubtotal, subtotal, stockBelowZero);
    }

    public static LineResult priceChanged(int lineNumber, String description, Money unitPrice, Money lineSubtotal,
                                          Money subtotal) {
        return new LineResult(Status.PRICE_CHANGED, lineNumber, description, unitPrice, lineSubtotal, subtotal, false);
    }

    public static LineResult unknownItem() {
        return new LineResult(Status.UNKNOWN_ITEM, 0, null, null, null, null, false);
    }

    public static LineResult notApproved() {
        return new LineResult(Status.NOT_APPROVED, 0, null, null, null, null, false);
    }
}
