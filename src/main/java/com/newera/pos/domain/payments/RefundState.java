package com.newera.pos.domain.payments;

/** Values of the design class diagrams and of the data model. */
public enum RefundState {
    CARD_REFUNDED,
    CASH_PAID,
    NEEDS_APPROVAL,
    PENDING
}
