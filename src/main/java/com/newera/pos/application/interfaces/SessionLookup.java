package com.newera.pos.application.interfaces;

/**
 * Answer of {@code StoreDatabaseSync.findSessionToReview} (Contract 29, FR-75), as agreed with Borja in review #71:
 * TO_REVIEW (the session exists and is to review), NOT_TO_REVIEW (it exists, to_review is false: 409),
 * NOT_FOUND (no session with this ID in the store database: 404), NOT_AVAILABLE (the store database cannot be reached: 409).
 */
public enum SessionLookup {
    TO_REVIEW,
    NOT_TO_REVIEW,
    NOT_FOUND,
    NOT_AVAILABLE
}
