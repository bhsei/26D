package com.newera.pos.application;

/**
 * StartUpResult: answer of {@code startUp()} (Contract 16, DSD startUp).
 * OK with the register ID (S-01 shows the login screen), or ERROR when the product catalog or the stored data
 * are not available (2a): no login screen is shown.
 */
public record StartUpResult(Status status, String registerID) {

    public enum Status { OK, ERROR }

    public static StartUpResult ok(String registerID) {
        return new StartUpResult(Status.OK, registerID);
    }

    public static StartUpResult error() {
        return new StartUpResult(Status.ERROR, null);
    }
}
