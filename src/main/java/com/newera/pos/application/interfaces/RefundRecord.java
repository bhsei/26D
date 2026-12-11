package com.newera.pos.application.interfaces;

import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;

/**
 * The refund of a saved return or rental return, with its current state (the last row of refund_status). Used by
 * {@code checkRefundStatus} and by {@code approveCashRefund} once the transaction is saved (Contract 9, §3.7).
 *
 * @param transactionType RETURN or RENTAL_RETURN
 */
public record RefundRecord(String refundID, String transactionID, String transactionType, TenderType tender,
                           Money amount, RefundState state, String reference) { }
