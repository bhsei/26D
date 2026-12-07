package com.newera.pos.application.interfaces;

/** Answer of the cash drawer: OPENED, or ERROR (the cashier opens it with the key, logged as manual, IR-14). */
public enum DrawerStatus {
    OPENED,
    ERROR
}
