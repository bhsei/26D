package com.newera.pos.application;

import com.newera.pos.domain.shared.Money;

/**
 * DamageResult: answer of {@code confirmDamage} (Contract 27): CONFIRMED (the whole deposit is kept, refund 0) or
 * NOT_APPROVED (not an active store manager or wrong PIN, 403: the condition stays pending, FR-52).
 */
public record DamageResult(Status status, Money refundTotal) {

    public enum Status { CONFIRMED, NOT_APPROVED }
}
