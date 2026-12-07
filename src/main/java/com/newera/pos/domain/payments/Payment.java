package com.newera.pos.domain.payments;

import com.newera.pos.domain.shared.Money;
import java.time.Instant;

/**
 * Payment: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public abstract class Payment {

    private Money amount;
    private Instant dateTime;
}
