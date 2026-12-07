package com.newera.pos.application;

import java.time.Instant;

/**
 * LoginResult: answer of {@code logIn(employeeID, pin)} (Contract 17, DSD logIn).
 * OK with the name of the cashier; when the local employee list was used (6c) {@code localListUsed} is true and
 * {@code lastUpdate} is the date and time of its last update, for the warning of the screen.
 * REFUSED with a reason. The PIN is never part of a result (NFR-08).
 */
public record LoginResult(Status status, Reason reason, String cashierName, boolean localListUsed, Instant lastUpdate) {

    public enum Status { OK, REFUSED }

    /**
     * Why the login was refused. REJECTED covers an unknown employee, an employee who is not an active cashier and a
     * wrong PIN (6a, 6b, 6c1, 6c3): the screen does not tell which one. NO_LOCAL_LIST (6c2) and LOCAL_LIST_TOO_OLD
     * (Contract 17, E-6) mean that the HR System is not available and the local list cannot be used.
     */
    public enum Reason { REJECTED, NO_LOCAL_LIST, LOCAL_LIST_TOO_OLD }

    public static LoginResult ok(String cashierName, boolean localListUsed, Instant lastUpdate) {
        return new LoginResult(Status.OK, null, cashierName, localListUsed, lastUpdate);
    }

    public static LoginResult refused(Reason reason) {
        return new LoginResult(Status.REFUSED, reason, null, false, null);
    }
}
