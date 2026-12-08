package com.newera.pos.application.interfaces;

import java.time.YearMonth;

/**
 * CardToken: what the card reader gives for a card (system_interfaces.md §4.2, IR-12): a token instead of the
 * card number, the last 4 digits for the receipt, and the expiry. The token is passed only to the Payment Service,
 * never stored or logged (DC-06, IR-10): {@link #toString()} does not show it.
 */
public record CardToken(String token, String last4, YearMonth expiry) {

    @Override
    public String toString() {
        return "CardToken[last4=" + last4 + ", expiry=" + expiry + "]";
    }
}
