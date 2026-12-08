package com.newera.pos.technical.logging;

import com.newera.pos.application.interfaces.DrawerReason;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.regex.Pattern;

/**
 * EventLog: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * First version (W13): the events are written to the slf4j log of the POS (logger {@code EventLog}).
 * The callers never pass card data or a PIN (IR-10, NFR-08, DC-06); as a second protection, any run of
 * 12 or more digits (a possible card number) is masked before it is written.
 */
public class EventLog {

    private static final Logger LOG = LoggerFactory.getLogger("EventLog");
    private static final Pattern CARD_NUMBER = Pattern.compile("\\d{12,}");

    public void logWarning(String message, String details) {
        LOG.warn(warningText(message, details));
    }

    public void logDrawerOpening(Instant time, String employeeID, DrawerReason reason) {
        LOG.info(drawerOpeningText(time, employeeID, reason));
    }

    public void logFailedAttempt(String system, Instant time, String error) {
        LOG.warn(failedAttemptText(system, time, error));
    }

    static String warningText(String message, String details) {
        return mask("Warning: " + message + (details == null ? "" : " (" + details + ")"));
    }

    static String drawerOpeningText(Instant time, String employeeID, DrawerReason reason) {
        return mask("Cash drawer opened at " + time + " by " + employeeID + ", reason " + reason);
    }

    static String failedAttemptText(String system, Instant time, String error) {
        return mask("Failed attempt: " + system + " at " + time + ": " + error);
    }

    static String mask(String text) {
        return CARD_NUMBER.matcher(text).replaceAll("****");
    }
}
