package com.newera.pos.application;

/**
 * The store manager of a request was not approved: unknown, not an active store manager, or wrong PIN (BR-04, FR-06).
 * The operations of ManagerHandler that do not have a result class throw it; the controller answers 403.
 */
public class NotApprovedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NotApprovedException() {
        super("Store manager approval needed");
    }
}
