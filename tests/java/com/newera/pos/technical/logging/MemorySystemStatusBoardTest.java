package com.newera.pos.technical.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.SystemStatusBoard;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** The board of the last call of each system (system_interfaces.md §3.8): what getSystemStatus() reads. */
class MemorySystemStatusBoardTest {

    private static final Instant T1 = Instant.parse("2026-12-14T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-14T10:01:00Z");

    // TC-UC4-190: a system without a call is unknown; the last call replaces the one before and the last success is kept
    @Test
    void TC_UC4_190_last_call_and_last_success() {
        MemorySystemStatusBoard board = new MemorySystemStatusBoard();
        assertTrue(board.last("HR System").isEmpty());

        board.report("HR System", true, T1);
        board.report("HR System", false, T2);

        SystemStatusBoard.Call call = board.last("HR System").orElseThrow();
        assertFalse(call.available());
        assertEquals(T2, call.at());
        assertEquals(T1, call.lastSuccess());
        assertTrue(board.last("Payment Service").isEmpty());          // the systems do not mix
    }

    // TC-UC4-191: a system that never answered has no last success
    @Test
    void TC_UC4_191_no_success_yet() {
        MemorySystemStatusBoard board = new MemorySystemStatusBoard();

        board.report("Tax Calculator", false, T1);

        assertNull(board.last("Tax Calculator").orElseThrow().lastSuccess());
    }
}
