package com.newera.pos.application.interfaces;

import com.newera.pos.domain.shared.Money;

/**
 * RefundRequest: refund request to the Payment Service (system_interfaces.md §4.1, IR-03).
 * The payment reference is the one of the original payment (DR-19); there is no card number.
 */
public record RefundRequest(String transactionID, String paymentReference, Money amount) { }
