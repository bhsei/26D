package com.newera.pos.application.interfaces;

import java.time.Instant;
import java.util.Optional;

/**
 * SystemStatusBoard: the result of the last call to each external system and to the store database, kept in memory
 * (system_interfaces.md §3.8, NFR-15). The adapters report every call they make; {@code getSystemStatus()} only reads
 * the board, so it never calls an external system and never makes the menu wait (NFR-02, NFR-18).
 */
public interface SystemStatusBoard {

    /** A board that keeps nothing: every system is UNKNOWN. */
    SystemStatusBoard NONE = new SystemStatusBoard() {
        @Override
        public void report(String system, boolean available, Instant at) {
        }

        @Override
        public Optional<Call> last(String system) {
            return Optional.empty();
        }
    };

    /** Reports the result of a call: {@code available} is false for a timeout or an error (NOT_AVAILABLE). */
    void report(String system, boolean available, Instant at);

    /** The last call to the system; empty when there was none since the start-up. */
    Optional<Call> last(String system);

    /**
     * @param available   result of the last call
     * @param at          time of the last call
     * @param lastSuccess time of the last call that was answered; null when none was
     */
    record Call(boolean available, Instant at, Instant lastSuccess) { }
}
