package com.newera.pos.domain.store;

import com.newera.pos.domain.shared.Money;
import java.time.Clock;
import java.util.UUID;

/**
 * Register: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * One register of the store. It has at most one open cashier session (DR-09).
 */
public class Register {

    private final String registerID;
    private final Clock clock;
    private CashierSession currentSession;

    public Register(String registerID, Clock clock) {
        this.registerID = registerID;
        this.clock = clock;
    }

    public String getRegisterID() {
        return registerID;
    }

    /**
     * Contract 18: opens a new session for the cashier. The start time is now and the session has no end time.
     *
     * @throws IllegalStateException when the register already has an open session (DR-09)
     */
    public CashierSession openSession(Employee cashier, Money amount) {
        if (currentSession != null) {
            throw new IllegalStateException("the register already has an open session");
        }
        // the session ID has to be unique across the registers of the store, so the register ID is part of it
        String sessionID = registerID + "-" + UUID.randomUUID();
        currentSession = new CashierSession(sessionID, cashier, clock.instant(), amount);
        return currentSession;
    }

    /** The open session, or null when there is none (before the login and after the closing). */
    public CashierSession currentSession() {
        return currentSession;
    }

    /** Contract 21: the register has no open session any more. */
    public void endSession() {
        currentSession = null;
    }
}
