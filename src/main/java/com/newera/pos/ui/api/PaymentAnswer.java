package com.newera.pos.ui.api;

import com.newera.pos.application.PaymentOutcome;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.TenderType;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The answer of {@code makePayment} for a sale, a rental and a rental return (system_interfaces.md §3.2, Contract 4):
 * 200 with {@code "result"} APPROVED, DECLINED, NOT_AVAILABLE or CARD_NOT_READ; 409 when the transaction is not ended
 * or already paid; 422 for a wrong amount. Never card data (IR-12, NFR-11): only the last 4 digits.
 */
public final class PaymentAnswer {

    private PaymentAnswer() {
    }

    /** The tender of the body: "CASH", "CREDIT_CARD" or "CHECK". */
    public static TenderType tender(String text) {
        try {
            return TenderType.valueOf(text);
        } catch (IllegalArgumentException e) {
            throw ApiException.invalid("Unknown tender " + text);
        }
    }

    /** The body of the answer, or the ApiException of a refused payment. */
    public static Map<String, Object> of(PaymentOutcome outcome) {
        if (outcome.status() == PaymentOutcome.Status.REFUSED) {
            throw refused(outcome.check());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("result", outcome.status());
        putIfNotNull(body, "reason", outcome.reason());
        putIfNotNull(body, "changeDue", outcome.changeDue());
        putIfNotNull(body, "drawerStatus", outcome.drawerStatus());
        putIfNotNull(body, "last4", outcome.last4());
        putIfNotNull(body, "authorizationCode", outcome.authorizationCode());
        putIfNotNull(body, "receiptNumber", outcome.receiptNumber());
        putIfNotNull(body, "printerStatus", outcome.printerStatus());
        return body;
    }

    private static ApiException refused(PayCheck check) {
        return switch (check) {
            case ALREADY_PAID -> ApiException.conflict("ALREADY_PAID", "The transaction is already paid");
            case WRONG_AMOUNT -> ApiException.rule("WRONG_AMOUNT",
                    "Cash must be at least the amount due; card and check exactly the amount due");
            default -> ApiException.conflict("NOT_ENDED", "The transaction is not ended, or nothing is due");
        };
    }

    private static void putIfNotNull(Map<String, Object> body, String key, Object value) {
        if (value != null) {
            body.put(key, value);
        }
    }
}
