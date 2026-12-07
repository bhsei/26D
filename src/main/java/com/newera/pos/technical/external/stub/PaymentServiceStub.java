package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.RefundRequest;
import com.newera.pos.domain.payments.TenderType;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stub of the Payment Service (DC-01, IR-01, IR-03, IR-15, IR-16). The real Payment Service is out of the
 * scope of the project.
 *
 * <p>Rules of the simulation, to be used in the tests and the demo:
 * <ul>
 *   <li>A card payment is approved, except when the card token starts with {@value #DECLINE_TOKEN}
 *       (declined, "insufficient funds"). The last 4 digits are the last 4 characters of the token.</li>
 *   <li>A check is approved, except when the amount is more than {@value #CHECK_LIMIT_CENTS} cents.</li>
 *   <li>The same transaction ID gives the same answer, so a retry does not charge twice (IR-16).</li>
 *   <li>A refund of a known payment reference is approved; {@code refundStatus} answers APPROVED for a
 *       refund it has approved and PROCESSING for a transaction it does not know (FR-26).</li>
 *   <li>{@code voidAuthorization} of an approved authorization is approved once (IR-15).</li>
 * </ul>
 */
public class PaymentServiceStub extends SimulatedSystem implements PaymentService {

    public static final String DECLINE_TOKEN = "DECLINE";
    public static final long CHECK_LIMIT_CENTS = 100_000;

    private final Map<String, PaymentResult> authorizations = new ConcurrentHashMap<>();
    private final Map<String, PaymentResult> refunds = new ConcurrentHashMap<>();
    private final Set<String> voided = ConcurrentHashMap.newKeySet();
    private final Set<String> paymentReferences = new HashSet<>();
    private int counter;

    @Override
    public PaymentResult authorize(PaymentRequest request) {
        simulateNetwork();
        return authorizations.computeIfAbsent(request.transactionID(), id -> decide(request));
    }

    private synchronized PaymentResult decide(PaymentRequest request) {
        if (request.tender() == TenderType.CREDIT_CARD) {
            String token = request.cardToken();
            if (token == null || token.isBlank()) {
                return PaymentResult.declined("no card token");
            }
            if (token.startsWith(DECLINE_TOKEN)) {
                return PaymentResult.declined("insufficient funds");
            }
            return approve(token.length() >= 4 ? token.substring(token.length() - 4) : token);
        }
        if (request.tender() == TenderType.CHECK) {
            if (request.amount().cents() > CHECK_LIMIT_CENTS) {
                return PaymentResult.declined("check amount over the limit");
            }
            return approve(null);
        }
        return PaymentResult.declined("tender not handled by the Payment Service: " + request.tender());
    }

    private PaymentResult approve(String last4) {
        counter++;
        String reference = String.format("PS-REF-%06d", counter);
        paymentReferences.add(reference);
        return PaymentResult.approved(String.format("AUTH%06d", counter), reference, last4);
    }

    @Override
    public PaymentResult refund(RefundRequest request) {
        simulateNetwork();
        return refunds.computeIfAbsent(request.transactionID(), id -> decideRefund(request));
    }

    private synchronized PaymentResult decideRefund(RefundRequest request) {
        if (!paymentReferences.contains(request.paymentReference())) {
            return PaymentResult.declined("unknown payment reference");
        }
        counter++;
        return PaymentResult.approved(String.format("RFND%06d", counter), request.paymentReference(), null);
    }

    @Override
    public PaymentResult refundStatus(String transactionID) {
        simulateNetwork();
        PaymentResult refund = refunds.get(transactionID);
        return refund != null ? refund : PaymentResult.processing();
    }

    @Override
    public PaymentResult voidAuthorization(String transactionID) {
        simulateNetwork();
        PaymentResult authorization = authorizations.get(transactionID);
        if (authorization == null || authorization.status() != PaymentResult.Status.APPROVED) {
            return PaymentResult.declined("no approved authorization for this transaction");
        }
        if (!voided.add(transactionID)) {
            return PaymentResult.declined("authorization already voided");
        }
        return PaymentResult.approved(authorization.authorizationCode(), authorization.paymentReference(), authorization.last4());
    }

    /** Payment references of approved payments, for the tests (a card payment made in an earlier run can be added). */
    public synchronized void addKnownPaymentReference(String paymentReference) {
        paymentReferences.add(paymentReference);
    }
}
