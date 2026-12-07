package com.newera.pos.application.interfaces;

/** Why the cash drawer is opened (IR-14, system_interfaces.md §5): every opening is logged with its reason. */
public enum DrawerReason {
    CASH_PAYMENT,
    CASH_REFUND,
    OPENING_COUNT,
    CLOSING_COUNT
}
