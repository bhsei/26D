package com.newera.pos.application.interfaces;

import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;

/**
 * PaymentRequest: authorization request to the Payment Service (system_interfaces.md §4.1, IR-01, IR-16).
 * The transaction ID is the same in every retry, so the Payment Service does not charge twice.
 * The card token comes from the card reader, is passed only to the Payment Service and is never stored
 * or logged (DC-06, IR-10): {@link #toString()} does not show it. It is null for a check.
 */
public record PaymentRequest(String transactionID, String registerID, Money amount, TenderType tender, String cardToken) {

    @Override
    public String toString() {
        return "PaymentRequest[transactionID=" + transactionID + ", registerID=" + registerID
                + ", amount=" + amount + ", tender=" + tender + "]";
    }
}
