package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.Acknowledgement;
import com.newera.pos.application.interfaces.AccountingSystem;
import com.newera.pos.application.interfaces.SystemStatusBoard;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.technical.logging.EventLog;

import java.time.Duration;

/**
 * AccountingSystemAdapter: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Calls the Accounting System (in our project the stub of DC-01) with the 5 s timeout of AD-07 and answers
 * NOT_AVAILABLE when there is no answer. It is called only by the {@code AccountingSender}, which keeps the record
 * in the queue until it is RECEIVED (IR-06, IR-07, AD-06).
 */
public class AccountingSystemAdapter implements AccountingSystem {

    public static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final AccountingSystem system;
    private final TimedCall timedCall;

    public AccountingSystemAdapter(AccountingSystem system, EventLog eventLog) {
        this(system, eventLog, TIMEOUT);
    }

    public AccountingSystemAdapter(AccountingSystem system, EventLog eventLog, Duration timeout) {
        this(system, eventLog, timeout, SystemStatusBoard.NONE);
    }

    /** The result of every call is also reported to the board that getSystemStatus() reads (system_interfaces.md §3.8). */
    public AccountingSystemAdapter(AccountingSystem system, EventLog eventLog, Duration timeout, SystemStatusBoard board) {
        this.system = system;
        this.timedCall = new TimedCall("Accounting System", timeout, eventLog, board);
    }

    @Override
    public Acknowledgement send(AccountingRecord record) {
        return timedCall.call(() -> system.send(record), Acknowledgement::notAvailable);
    }
}
