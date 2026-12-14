package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.SystemStatusBoard;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.domain.transactions.TaxRequest;
import com.newera.pos.technical.logging.EventLog;

import java.time.Duration;

/**
 * TaxCalculatorAdapter: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Calls the Tax Calculator (in our project the stub of DC-01) with the 5 s timeout of IR-05 and answers
 * NOT_AVAILABLE when there is no answer; the handler then applies the default tax rate (AD-07).
 */
public class TaxCalculatorAdapter implements TaxCalculator {

    public static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final TaxCalculator system;
    private final TimedCall timedCall;

    public TaxCalculatorAdapter(TaxCalculator system, EventLog eventLog) {
        this(system, eventLog, TIMEOUT);
    }

    public TaxCalculatorAdapter(TaxCalculator system, EventLog eventLog, Duration timeout) {
        this(system, eventLog, timeout, SystemStatusBoard.NONE);
    }

    /** The result of every call is also reported to the board that getSystemStatus() reads (system_interfaces.md §3.8). */
    public TaxCalculatorAdapter(TaxCalculator system, EventLog eventLog, Duration timeout, SystemStatusBoard board) {
        this.system = system;
        this.timedCall = new TimedCall("Tax Calculator", timeout, eventLog, board);
    }

    @Override
    public TaxResult calculateTax(TaxRequest request) {
        return timedCall.call(() -> system.calculateTax(request), TaxResult::notAvailable);
    }
}
