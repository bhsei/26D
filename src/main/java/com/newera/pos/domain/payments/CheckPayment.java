package com.newera.pos.domain.payments;

import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * CheckPayment: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * A check authorized by the Payment Service (IR-16).
 */
public class CheckPayment extends Payment {

    private String authorizationCode;

    public CheckPayment(Money amount, Instant dateTime, String authorizationCode) {
        super(amount, dateTime);
        this.authorizationCode = authorizationCode;
    }

    public String getAuthorizationCode() {
        return authorizationCode;
    }

    @Override
    public TenderType tender() {
        return TenderType.CHECK;
    }
}
