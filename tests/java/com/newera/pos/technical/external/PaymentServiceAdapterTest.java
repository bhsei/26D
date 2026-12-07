package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.technical.external.stub.PaymentServiceStub;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentServiceAdapterTest {

    private static final String TOKEN = "tok-secret-4242";

    private final PaymentServiceStub stub = new PaymentServiceStub();
    private final RecordingEventLog log = new RecordingEventLog();
    private final PaymentServiceAdapter adapter = new PaymentServiceAdapter(stub, log, Duration.ofMillis(200));

    private final PaymentRequest request =
            new PaymentRequest("R1-T0001", "R1", Money.ofCents(13476), TenderType.CREDIT_CARD, TOKEN);

    @Test
    void passesTheAnswerOfThePaymentService() {
        PaymentResult result = adapter.authorize(request);

        assertEquals(PaymentResult.Status.APPROVED, result.status());
        assertEquals("4242", result.last4());
        assertTrue(log.failedAttempts.isEmpty());
    }

    @Test
    void answersNotAvailableAfterTheTimeout() {
        stub.setDelay(Duration.ofSeconds(2));

        assertEquals(PaymentResult.Status.NOT_AVAILABLE, adapter.authorize(request).status());
        assertEquals(PaymentResult.Status.NOT_AVAILABLE, adapter.voidAuthorization("R1-T0001").status());
        assertEquals(List.of("Payment Service: timeout after 200 ms", "Payment Service: timeout after 200 ms"),
                log.failedAttempts);
    }

    @Test
    void answersNotAvailableWhenThePaymentServiceIsOffline() {
        stub.setOffline(true);

        assertEquals(PaymentResult.Status.NOT_AVAILABLE, adapter.refundStatus("R1-T0009").status());
        assertEquals(1, log.failedAttempts.size());
    }

    @Test
    void neverLogsTheCardToken() {
        stub.setOffline(true);

        adapter.authorize(request);

        assertFalse(log.failedAttempts.get(0).contains(TOKEN));
        assertFalse(request.toString().contains(TOKEN));
    }

    @Test
    void usesTheTimeoutOfIr02ByDefault() {
        assertEquals(Duration.ofSeconds(10), PaymentServiceAdapter.TIMEOUT);
    }
}
