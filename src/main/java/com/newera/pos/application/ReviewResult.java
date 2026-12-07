package com.newera.pos.application;

/**
 * ReviewResult: answer of {@code confirmSessionReview(...)} (Contract 29, DSD confirmSessionReview).
 * OK (200); INVALID_REASON (400); NOT_APPROVED, the manager or the PIN is not valid (403);
 * STORE_NOT_AVAILABLE (409); NOT_FOUND (404); NOT_TO_REVIEW, already reviewed (409).
 */
public enum ReviewResult {
    OK,
    INVALID_REASON,
    NOT_APPROVED,
    STORE_NOT_AVAILABLE,
    NOT_FOUND,
    NOT_TO_REVIEW
}
