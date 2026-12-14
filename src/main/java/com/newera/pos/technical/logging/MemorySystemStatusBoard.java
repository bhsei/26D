package com.newera.pos.technical.logging;

import com.newera.pos.application.interfaces.SystemStatusBoard;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The SystemStatusBoard of the POS: the last call of each system, in memory (it is only a status, nothing to keep after
 * a restart: until the first call every system is UNKNOWN). Written by the threads of the adapters and of the
 * background jobs, read by the thread of the web server.
 */
public class MemorySystemStatusBoard implements SystemStatusBoard {

    private final Map<String, Call> calls = new ConcurrentHashMap<>();

    @Override
    public void report(String system, boolean available, Instant at) {
        calls.merge(system, new Call(available, at, available ? at : null), (old, now) ->
                new Call(available, at, available ? at : old.lastSuccess()));
    }

    @Override
    public Optional<Call> last(String system) {
        return Optional.ofNullable(calls.get(system));
    }
}
