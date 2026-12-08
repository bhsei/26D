package com.newera.pos.application;

import com.newera.pos.domain.payments.TenderType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * PaymentMethods: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * The payment methods of the configuration, one per tender (AD-08): a new tender is one more PaymentMethod and
 * changes no handler (NFR-09). Shared by UC1, UC3 and UC5.
 */
public class PaymentMethods {

    private final Map<TenderType, PaymentMethod> methods = new EnumMap<>(TenderType.class);
    private final Predicate<TenderType> available;

    /**
     * @param methods   the tenders enabled in the configuration (check only if the store accepts checks)
     * @param available whether a tender can be used now (for example a card while the Payment Service answers)
     */
    public PaymentMethods(List<PaymentMethod> methods, Predicate<TenderType> available) {
        for (PaymentMethod m : methods) {
            this.methods.put(m.tenderType(), m);
        }
        this.available = available;
    }

    /** All the tenders of the configuration are available. */
    public PaymentMethods(List<PaymentMethod> methods) {
        this(methods, tender -> true);
    }

    /** @throws IllegalArgumentException when the tender is not enabled in this store (answered with 400) */
    public PaymentMethod get(TenderType tender) {
        PaymentMethod method = methods.get(tender);
        if (method == null) {
            throw new IllegalArgumentException("the tender " + tender + " is not accepted in this store");
        }
        return method;
    }

    public List<TenderStatus> availableTenders() {
        List<TenderStatus> result = new ArrayList<>();
        for (TenderType tender : methods.keySet()) {
            result.add(new TenderStatus(tender, available.test(tender)));
        }
        return result;
    }
}
