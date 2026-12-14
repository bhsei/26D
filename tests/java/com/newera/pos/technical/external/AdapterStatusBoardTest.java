package com.newera.pos.technical.external;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.logging.MemorySystemStatusBoard;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * The adapters report the result of every call to the board that getSystemStatus() reads (system_interfaces.md §3.8).
 * The four adapters use the same TimedCall, so the HR System adapter stands for them.
 */
class AdapterStatusBoardTest {

    private final HRSystemStub stub = new HRSystemStub();
    private final MemorySystemStatusBoard board = new MemorySystemStatusBoard();
    private final HRSystemAdapter adapter = new HRSystemAdapter(stub, new RecordingEventLog(), Duration.ofMillis(200), board);

    // TC-UC4-192: an answered call is AVAILABLE, a call without answer is NOT_AVAILABLE, and the system is back after the next answer
    @Test
    void TC_UC4_192_calls_are_reported_to_the_board() {
        assertTrue(board.last("HR System").isEmpty());

        adapter.checkEmployee("E-100", "1234");
        assertTrue(board.last("HR System").orElseThrow().available());

        stub.setOffline(true);
        adapter.employeeList();
        assertFalse(board.last("HR System").orElseThrow().available());

        stub.setOffline(false);
        adapter.employeeList();
        assertTrue(board.last("HR System").orElseThrow().available());
    }
}
