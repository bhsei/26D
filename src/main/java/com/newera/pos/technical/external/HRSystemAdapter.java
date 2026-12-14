package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeListResult;
import com.newera.pos.application.interfaces.HRSystem;
import com.newera.pos.application.interfaces.SystemStatusBoard;
import com.newera.pos.technical.logging.EventLog;

import java.time.Duration;

/**
 * HRSystemAdapter: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Calls the HR System (in our project the stub of DC-01) with the 5 s timeout of IR-09 and answers
 * NOT_AVAILABLE when there is no answer; the handler then uses the local employee list (UC4 6c, AD-07).
 * The PIN is passed to the HR System only and is never logged (NFR-08).
 */
public class HRSystemAdapter implements HRSystem {

    public static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HRSystem system;
    private final TimedCall timedCall;

    public HRSystemAdapter(HRSystem system, EventLog eventLog) {
        this(system, eventLog, TIMEOUT);
    }

    public HRSystemAdapter(HRSystem system, EventLog eventLog, Duration timeout) {
        this(system, eventLog, timeout, SystemStatusBoard.NONE);
    }

    /** The result of every call is also reported to the board that getSystemStatus() reads (system_interfaces.md §3.8). */
    public HRSystemAdapter(HRSystem system, EventLog eventLog, Duration timeout, SystemStatusBoard board) {
        this.system = system;
        this.timedCall = new TimedCall("HR System", timeout, eventLog, board);
    }

    @Override
    public EmployeeCheck checkEmployee(String employeeID, String pin) {
        return timedCall.call(() -> system.checkEmployee(employeeID, pin), () -> EmployeeCheck.notAvailable(employeeID));
    }

    @Override
    public EmployeeListResult employeeList() {
        return timedCall.call(system::employeeList, EmployeeListResult::notAvailable);
    }
}
