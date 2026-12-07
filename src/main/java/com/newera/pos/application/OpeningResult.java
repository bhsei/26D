package com.newera.pos.application;

/**
 * OpeningResult: answer of {@code enterOpeningCash(amount)} (Contract 18, DSD enterOpeningCash).
 * OK with the ID of the new session; INVALID_AMOUNT (8a); NOT_LOGGED_IN when {@code logIn} was not accepted
 * before (409); SESSION_ALREADY_OPEN when the register already has an open session (DR-09, 409).
 */
public record OpeningResult(Status status, String sessionID) {

    public enum Status { OK, INVALID_AMOUNT, NOT_LOGGED_IN, SESSION_ALREADY_OPEN }

    public static OpeningResult ok(String sessionID) {
        return new OpeningResult(Status.OK, sessionID);
    }

    public static OpeningResult of(Status status) {
        return new OpeningResult(status, null);
    }
}
