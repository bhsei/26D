package com.newera.pos.domain.payments;

import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * CreditCardPayment: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Only the last 4 digits of the card are kept (DR-05, NFR-11); the payment reference is used for a refund (DR-19).
 */
public class CreditCardPayment extends Payment {

    private String last4;
    private String authorizationCode;
    private String paymentReference;

    public CreditCardPayment(Money amount, Instant dateTime, String last4, String authorizationCode,
                             String paymentReference) {
        super(amount, dateTime);
        this.last4 = last4;
        this.authorizationCode = authorizationCode;
        this.paymentReference = paymentReference;
    }

    public String getLast4() {
        return last4;
    }

    public String getAuthorizationCode() {
        return authorizationCode;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    @Override
    public TenderType tender() {
        return TenderType.CREDIT_CARD;
    }
}
