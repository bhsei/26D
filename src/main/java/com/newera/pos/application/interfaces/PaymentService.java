package com.newera.pos.application.interfaces;

/**
 * PaymentService: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface PaymentService {

    PaymentResult authorize(PaymentRequest request);

    PaymentResult refund(RefundRequest request);

    PaymentResult refundStatus(String transactionID);

    PaymentResult voidAuthorization(String transactionID);
}
