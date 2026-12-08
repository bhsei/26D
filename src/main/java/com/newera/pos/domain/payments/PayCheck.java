package com.newera.pos.domain.payments;

/**
 * PayCheck: answer of {@code Transaction.canBePaid(amount, tender)} (Contract 4, preconditions).
 * NOT_COMPLETE and ALREADY_PAID are answered with 409, WRONG_AMOUNT with 422 (system_interfaces.md §2, BR-18).
 */
public enum PayCheck {
    OK,
    NOT_COMPLETE,
    ALREADY_PAID,
    WRONG_AMOUNT
}
