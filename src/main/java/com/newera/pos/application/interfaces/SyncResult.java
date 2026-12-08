package com.newera.pos.application.interfaces;

/**
 * Answer of {@code copyMasterDataDown} and {@code sendWaitingRecordsUp} (AD-05): the background jobs read it to decide
 * when to try again, and the log of failed communications (IR-10) gets the message.
 *
 * @param status   OK; NOT_AVAILABLE when the store database cannot be reached (nothing was lost, the records wait);
 *                 FAILED when the store database refused a record (the record and the ones after it stay in the list)
 * @param count    records sent (up), or rows copied (down)
 * @param message  what failed; null when OK
 */
public record SyncResult(Status status, int count, String message) {

    public enum Status { OK, NOT_AVAILABLE, FAILED }

    public static SyncResult ok(int count) {
        return new SyncResult(Status.OK, count, null);
    }

    public static SyncResult notAvailable(String message) {
        return new SyncResult(Status.NOT_AVAILABLE, 0, message);
    }

    public static SyncResult failed(int count, String message) {
        return new SyncResult(Status.FAILED, count, message);
    }

    public boolean isOk() {
        return status == Status.OK;
    }
}
