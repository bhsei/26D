package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.RefundRequest;
import com.newera.pos.application.interfaces.SystemStatusBoard;
import com.newera.pos.technical.logging.EventLog;

import java.time.Duration;

/**
 * PaymentServiceAdapter: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Calls the Payment Service (in our project the stub of DC-01) with the 10 s timeout of IR-02 and answers
 * NOT_AVAILABLE when there is no answer; the payment method and the handler decide the fallback (AD-07).
 * The card token is passed to the Payment Service only and is never logged (DC-06, IR-10).
 */
public class PaymentServiceAdapter implements PaymentService {

    public static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final PaymentService system;
    private final TimedCall timedCall;

    public PaymentServiceAdapter(PaymentService system, EventLog eventLog) {
        this(system, eventLog, TIMEOUT);
    }

    public PaymentServiceAdapter(PaymentService system, EventLog eventLog, Duration timeout) {
        this(system, eventLog, timeout, SystemStatusBoard.NONE);
    }

    /** The result of every call is also reported to the board that getSystemStatus() reads (system_interfaces.md §3.8). */
    public PaymentServiceAdapter(PaymentService system, EventLog eventLog, Duration timeout, SystemStatusBoard board) {
        this.system = system;
        this.timedCall = new TimedCall("Payment Service", timeout, eventLog, board);
    }

    @Override
    public PaymentResult authorize(PaymentRequest request) {
        return timedCall.call(() -> system.authorize(request), PaymentServiceAdapter::notAvailable);
    }

    @Override
    public PaymentResult refund(RefundRequest request) {
        return timedCall.call(() -> system.refund(request), PaymentServiceAdapter::notAvailable);
    }

    @Override
    public PaymentResult refundStatus(String transactionID) {
        return timedCall.call(() -> system.refundStatus(transactionID), PaymentServiceAdapter::notAvailable);
    }

    @Override
    public PaymentResult voidAuthorization(String transactionID) {
        return timedCall.call(() -> system.voidAuthorization(transactionID), PaymentServiceAdapter::notAvailable);
    }

    private static PaymentResult notAvailable() {
        return PaymentResult.notAvailable("Payment Service not available");
    }
}
