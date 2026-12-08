package com.newera.pos.application.interfaces;

import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * SessionToReview: a cashier session of any register with a cash difference larger than 5.00, waiting for the review
 * of a store manager (FR-74). The difference is closing cash minus expected cash: negative when cash is missing.
 */
public record SessionToReview(String sessionID, String registerID, String employeeID, Instant startTime, Instant endTime,
                              Money difference, boolean interrupted) {
}
