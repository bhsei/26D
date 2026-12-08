package com.newera.pos.technical.devices;

import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.application.interfaces.DrawerReason;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.technical.logging.EventLog;

import java.time.Clock;

/**
 * CashDrawerDriver: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * In our project the cash drawer is simulated (DC-01, AD-10). Every opening is logged in the EventLog with the time,
 * the employee and the reason (IR-14). A drawer that does not open answers ERROR; the cashier then opens it with the
 * key and the handler logs it as manual.
 */
public class CashDrawerDriver implements CashDrawer {

    private final EventLog eventLog;
    private final Clock clock;
    private volatile boolean jammed;

    public CashDrawerDriver(EventLog eventLog) {
        this(eventLog, Clock.systemUTC());
    }

    public CashDrawerDriver(EventLog eventLog, Clock clock) {
        this.eventLog = eventLog;
        this.clock = clock;
    }

    @Override
    public DrawerStatus open(DrawerReason reason, String employeeID) {
        if (jammed) {
            return DrawerStatus.ERROR;
        }
        eventLog.logDrawerOpening(clock.instant(), employeeID, reason);
        return DrawerStatus.OPENED;
    }

    /** A jammed drawer does not open (to test the fallback of IR-14). */
    public void setJammed(boolean jammed) {
        this.jammed = jammed;
    }
}
