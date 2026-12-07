package com.newera.pos.technical.external;

import com.newera.pos.technical.logging.EventLog;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Calls an external system with a timeout (AD-07). When there is no answer in time, or the call fails,
 * the failure is logged in the EventLog (without card data, IR-10) and the fallback answer is returned,
 * so the adapter returns NOT_AVAILABLE instead of an error (system_interfaces.md §4).
 */
final class TimedCall {

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "external-call");
        thread.setDaemon(true);
        return thread;
    });

    private final String system;
    private final Duration timeout;
    private final EventLog eventLog;

    TimedCall(String system, Duration timeout, EventLog eventLog) {
        this.system = system;
        this.timeout = timeout;
        this.eventLog = eventLog;
    }

    <T> T call(Supplier<T> action, Supplier<T> fallback) {
        Future<T> future = EXECUTOR.submit(action::get);
        try {
            T answer = future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (answer == null) {
                return fail("no answer", fallback);
            }
            return answer;
        } catch (TimeoutException e) {
            future.cancel(true);
            return fail("timeout after " + timeout.toMillis() + " ms", fallback);
        } catch (ExecutionException e) {
            return fail(e.getCause().getClass().getSimpleName(), fallback);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            return fail("interrupted", fallback);
        }
    }

    private <T> T fail(String error, Supplier<T> fallback) {
        // Only the kind of error is logged, never the request, so no card data reaches the log (IR-10).
        eventLog.logFailedAttempt(system, Instant.now(), error);
        return fallback.get();
    }
}
