package com.newera.pos.application;

import com.newera.pos.application.interfaces.DrawerStatus;

/**
 * CloseResult: answer of {@code closeSession()} (Contract 19) and of {@code confirmCloseSession()} (Contract 21).
 * closeSession: OK with the status of the drawer, or REFUSED while a transaction is open (2a, 409).
 * confirmCloseSession: OK with {@code toReview} (warning 4b), or NO_CLOSING_CASH when the closing count was not
 * entered (409). NO_SESSION (409) in both when the register has no open session.
 */
public record CloseResult(Status status, DrawerStatus drawerStatus, boolean toReview) {

    public enum Status { OK, REFUSED, NO_SESSION, NO_CLOSING_CASH }

    /** closeSession accepted: the drawer was opened for the closing count. */
    public static CloseResult drawerOpened(DrawerStatus drawerStatus) {
        return new CloseResult(Status.OK, drawerStatus, false);
    }

    /** confirmCloseSession accepted. */
    public static CloseResult closed(boolean toReview) {
        return new CloseResult(Status.OK, null, toReview);
    }

    public static CloseResult of(Status status) {
        return new CloseResult(status, null, false);
    }
}
