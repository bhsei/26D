package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.RefundRequest;

/**
 * PaymentServiceAdapter: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class PaymentServiceAdapter implements PaymentService {

    @Override
    public PaymentResult authorize(PaymentRequest request) {
        throw new UnsupportedOperationException("TODO: PaymentServiceAdapter.authorize");
    }

    @Override
    public PaymentResult refund(RefundRequest request) {
        throw new UnsupportedOperationException("TODO: PaymentServiceAdapter.refund");
    }

    @Override
    public PaymentResult refundStatus(String transactionID) {
        throw new UnsupportedOperationException("TODO: PaymentServiceAdapter.refundStatus");
    }

    @Override
    public PaymentResult voidAuthorization(String transactionID) {
        throw new UnsupportedOperationException("TODO: PaymentServiceAdapter.voidAuthorization");
    }
}
