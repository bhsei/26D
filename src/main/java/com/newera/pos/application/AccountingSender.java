package com.newera.pos.application;

import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.AccountingSystem;
import com.newera.pos.application.interfaces.Acknowledgement;
import com.newera.pos.application.interfaces.QueuedRecord;
import com.newera.pos.domain.transactions.RecordStatus;
import com.newera.pos.technical.logging.EventLog;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * AccountingSender: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * The background job of AD-06 (IR-06, IR-07, FR-42): it takes the first record of the {@link AccountingQueue}, sends it
 * to the Accounting System and deletes it only after RECEIVED (DR-12). A record that is not RECEIVED stays first: the
 * sender never skips a record, because the order must be kept (IR-07). A record that was REJECTED is not sent again by
 * the sender: it blocks the queue until a store manager corrects and resends it (AD-06); meanwhile the sender only looks at
 * the queue every {@code idleWait}.
 *
 * <p>The sender is not a periodic task. Each run schedules the next one with {@code executor.schedule(task, wait)}, so the
 * wait can change: no wait after RECEIVED (the next record goes at once), the next step of {@code waitTimes} after
 * NOT_AVAILABLE (proposed 5 s, 10 s, 30 s, 60 s and then 5 min, configurable), and {@code idleWait} when the
 * queue is empty. The executor is shared and created by the wiring (at least 2 threads, daemon threads): it is never
 * created or shut down here; {@link #stop()} only cancels the next run.
 *
 * <p>Every {@code Throwable} of a run is caught, so the chain of runs never ends by itself. Only the system, the time and
 * the answer are logged, never the content of the record (IR-10, NFR-08).
 */
public class AccountingSender {

    /** Waiting times after a failed attempt (AD-06): 5 s, 10 s, 30 s, 60 s and then every 5 minutes. */
    static final List<Duration> DEFAULT_WAIT_TIMES = List.of(
            Duration.ofSeconds(5), Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofSeconds(60),
            Duration.ofMinutes(5));

    /** The name of the system in the log of failed communications (IR-10). */
    static final String ACCOUNTING_SYSTEM = "Accounting System";

    private final ScheduledExecutorService executor;
    private final AccountingQueue queue;
    private final AccountingSystem accountingSystem;
    private final EventLog log;
    private final Clock clock;
    private final List<Duration> waitTimes;
    private final Duration idleWait;

    private ScheduledFuture<?> next;
    private boolean started;
    private boolean stopped;
    private int errors;                                      // runs in a row that ended with an exception

    /** Waiting times of AD-06; when the queue is empty the sender looks again after the first waiting time. */
    public AccountingSender(ScheduledExecutorService executor, AccountingQueue queue, AccountingSystem accountingSystem,
                            EventLog log, Clock clock) {
        this(executor, queue, accountingSystem, log, clock, DEFAULT_WAIT_TIMES, DEFAULT_WAIT_TIMES.get(0));
    }

    /**
     * @param waitTimes waiting times after a failed attempt, in order; the last one is repeated (not empty, none negative)
     * @param idleWait  time before looking at the queue again when it is empty (not negative)
     */
    public AccountingSender(ScheduledExecutorService executor, AccountingQueue queue, AccountingSystem accountingSystem,
                            EventLog log, Clock clock, List<Duration> waitTimes, Duration idleWait) {
        this.executor = Objects.requireNonNull(executor);
        this.queue = Objects.requireNonNull(queue);
        this.accountingSystem = Objects.requireNonNull(accountingSystem);
        this.log = Objects.requireNonNull(log);
        this.clock = Objects.requireNonNull(clock);
        this.waitTimes = List.copyOf(waitTimes);
        this.idleWait = Objects.requireNonNull(idleWait);
        if (this.waitTimes.isEmpty() || this.waitTimes.stream().anyMatch(d -> d.isNegative()) || idleWait.isNegative()) {
            throw new IllegalArgumentException("waiting times must exist and not be negative");
        }
    }

    /**
     * Schedules the first run at once and returns: it never waits for the sending (NFR-02). The records waiting from a
     * previous session are sent from this first run (UC4 step 3, FR-42). A second call does nothing.
     */
    public synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        stopped = false;
        schedule(Duration.ZERO);
    }

    /** Cancels the next run; a run that is in progress ends normally. The records stay in the queue (sent at the next start-up). */
    public synchronized void stop() {
        stopped = true;
        started = false;
        if (next != null) {
            next.cancel(false);
            next = null;
        }
    }

    /** One run: send the first record, then schedule the next run. Nothing leaves this method. */
    private void sendFirst() {
        Duration wait = idleWait;
        try {
            Optional<QueuedRecord> first = queue.takeFirst();
            // a record that the Accounting System refused is not sent again until a store manager corrects and resends
            // it (status WAITING again, attempts 0): it blocks the queue on purpose (AD-06, IR-07), so the sender waits as
            // with an empty queue
            if (first.isPresent() && first.get().status() != RecordStatus.REJECTED) {
                wait = sendRecord(first.get());
            }
            errors = 0;
        } catch (Throwable t) {
            // the queue or the system failed in an unexpected way: log the type only and try again later
            errors++;
            logFailure("error " + t.getClass().getSimpleName());
            wait = nextWait(errors);
        } finally {
            schedule(wait);
        }
    }

    /** Sends one record and gives the time to wait before the next run. */
    private Duration sendRecord(QueuedRecord queued) {
        Acknowledgement answer = accountingSystem.send(queued.record());
        switch (answer.status()) {
            case RECEIVED -> {
                queue.delete(queued.seq());                  // only after RECEIVED (DR-12)
                return Duration.ZERO;                        // the next record goes at once; the waiting time starts again
            }
            case REJECTED -> {
                String reason = answer.reason() == null ? "REJECTED" : answer.reason();
                queue.markFailedAttempt(queued.seq(), reason);   // stays first, with its reason (IR-07)
                logFailure("REJECTED: " + reason);
                return idleWait;                             // no backoff: it is refused again until it is corrected
            }
            default -> {
                // one more attempt; the adapter already logged the failed communication (IR-10), so it is not logged
                // again here
                queue.markFailedAttempt(queued.seq(), null);
            }
        }
        return nextWait(queued.attempts() + 1);
    }

    /**
     * The time to wait after the given number of failed attempts of the same record: the first waiting time after the
     * first failure, the next one after the second, and so on; the last one is repeated. No failed attempt: no wait.
     */
    private Duration nextWait(int attempts) {
        if (attempts <= 0) {
            return Duration.ZERO;
        }
        return waitTimes.get(Math.min(attempts, waitTimes.size()) - 1);
    }

    /** Schedules the next run with its own wait (not a periodic task). */
    private synchronized void schedule(Duration wait) {
        if (stopped || !started) {
            return;
        }
        try {
            next = executor.schedule(this::sendFirst, wait.toMillis(), TimeUnit.MILLISECONDS);
        } catch (Throwable t) {
            // the executor refuses (it was shut down): the chain ends, the records stay in the queue
            started = false;
            logFailure("not scheduled: " + t.getClass().getSimpleName());
        }
    }

    /** IR-10: system, time and error; a failure of the log itself must not end the chain either. */
    private void logFailure(String error) {
        try {
            log.logFailedAttempt(ACCOUNTING_SYSTEM, clock.instant(), error);
        } catch (Throwable ignored) {
            // nothing else can be done here
        }
    }
}
