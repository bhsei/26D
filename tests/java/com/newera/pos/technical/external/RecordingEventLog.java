package com.newera.pos.technical.external;

import com.newera.pos.technical.logging.EventLog;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Fake EventLog for the tests of the adapters: keeps the failed attempts in memory. */
class RecordingEventLog extends EventLog {

    final List<String> failedAttempts = new ArrayList<>();

    @Override
    public synchronized void logFailedAttempt(String system, Instant time, String error) {
        failedAttempts.add(system + ": " + error);
    }
}
