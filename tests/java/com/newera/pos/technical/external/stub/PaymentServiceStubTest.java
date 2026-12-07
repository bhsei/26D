package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.RefundRequest;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PaymentServiceStubTest {

    private final PaymentServiceStub stub = new PaymentServiceStub();

    private static PaymentRequest card(String transactionID, String token) {
        return new PaymentRequest(transactionID, "R1", Money.ofCents(5000), TenderType.CREDIT_CARD, token);
    }

    private static PaymentRequest check(String transactionID, long cents) {
        return new PaymentRequest(transactionID, "R1", Money.ofCents(cents), TenderType.CHECK, null);
    }

    @Test
    void approvesACardPaymentWithTheLast4Digits() {
        PaymentResult result = stub.authorize(card("T1", "tok-1234-5678-4242"));

        assertEquals(PaymentResult.Status.APPROVED, result.status());
        assertEquals("4242", result.last4());
        assertNotNull(result.authorizationCode());
        assertNotNull(result.paymentReference());
    }

    @Test
    void declinesACardWithTheDeclineToken() {
        PaymentResult result = stub.authorize(card("T1", PaymentServiceStub.DECLINE_TOKEN + "-0002"));

        assertEquals(PaymentResult.Status.DECLINED, result.status());
        assertEquals("insufficient funds", result.reason());
    }

    @Test
    void givesTheSameAnswerForARetryWithTheSameTransactionID() {
        PaymentResult first = stub.authorize(card("T1", "tok-4242"));
        PaymentResult retry = stub.authorize(card("T1", "tok-4242"));

        assertEquals(first, retry);
    }

    @Test
    void approvesACheckUpToTheLimit() {
        assertEquals(PaymentResult.Status.APPROVED,
                stub.authorize(check("T1", PaymentServiceStub.CHECK_LIMIT_CENTS)).status());
        assertEquals(PaymentResult.Status.DECLINED,
                stub.authorize(check("T2", PaymentServiceStub.CHECK_LIMIT_CENTS + 1)).status());
    }

    @Test
    void refundsAKnownPaymentAndReportsItsStatus() {
        String reference = stub.authorize(card("T1", "tok-4242")).paymentReference();

        PaymentResult refund = stub.refund(new RefundRequest("T2", reference, Money.ofCents(5000)));

        assertEquals(PaymentResult.Status.APPROVED, refund.status());
        assertEquals(PaymentResult.Status.APPROVED, stub.refundStatus("T2").status());
        assertEquals(PaymentResult.Status.PROCESSING, stub.refundStatus("T-unknown").status());
    }

    @Test
    void declinesARefundOfAnUnknownPayment() {
        PaymentResult refund = stub.refund(new RefundRequest("T2", "PS-REF-999999", Money.ofCents(5000)));

        assertEquals(PaymentResult.Status.DECLINED, refund.status());
    }

    @Test
    void voidsAnApprovedAuthorizationOnce() {
        stub.authorize(card("T1", "tok-4242"));

        assertEquals(PaymentResult.Status.APPROVED, stub.voidAuthorization("T1").status());
        assertEquals(PaymentResult.Status.DECLINED, stub.voidAuthorization("T1").status());
        assertEquals(PaymentResult.Status.DECLINED, stub.voidAuthorization("T-unknown").status());
    }
}
