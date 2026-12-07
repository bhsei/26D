package com.newera.pos.technical.logging;

import com.newera.pos.application.interfaces.DrawerReason;
import java.time.Instant;

/**
 * EventLog: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class EventLog {

    public void logWarning(String message, String details) {
        throw new UnsupportedOperationException("TODO: EventLog.logWarning");
    }

    public void logDrawerOpening(Instant time, String employeeID, DrawerReason reason) {
        throw new UnsupportedOperationException("TODO: EventLog.logDrawerOpening");
    }

    public void logFailedAttempt(String system, Instant time, String error) {
        throw new UnsupportedOperationException("TODO: EventLog.logFailedAttempt");
    }
}
