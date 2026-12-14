package com.newera.pos.application.interfaces;

import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * PendingRefund: a card refund of a return or a rental return of this register whose result is not known yet
 * (the Payment Service did not answer, UC2 ext. 9b2b). {@code checkRefundStatus()} completes it (Contract 30).
 *
 * @param transactionID the return or the rental return
 * @param kind          {@code RETURN} or {@code RENTAL_RETURN}, the type of that transaction (system_interfaces.md §3.8)
 * @param refundID      the refund
 * @param amount        the amount to refund
 * @param reference     the reference of the Payment Service, to ask for the result; null when there is none
 * @param since         when the refund became pending
 */
public record PendingRefund(String transactionID, String kind, String refundID, Money amount, String reference, Instant since) {
}
