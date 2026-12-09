package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.Uc4Fakes.RecordingLog;
import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.AccountingSystem;
import com.newera.pos.application.interfaces.Acknowledgement;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.QueuedRecord;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.RecordStatus;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of AccountingSender (AD-06, IR-06, IR-07, DR-12, FR-42). The executor is a fake that records each
 * {@code schedule(task, delay, unit)} and lets the test run the task by hand; the queue and the Accounting System are
 * in-memory fakes. No thread and no waiting.
 */
class AccountingSenderTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);

    /** What one call of schedule gave to the executor. */
    record Scheduled(Runnable task, long delay, TimeUnit unit, boolean[] cancelled) { }

    /** EventLog that keeps the failed attempts in memory (IR-10). */
    static class FailedAttemptLog extends RecordingLog {
        final List<String> failed = new ArrayList<>();

        @Override
        public synchronized void logFailedAttempt(String system, Instant time, String error) {
            failed.add(system + " | " + time + " | " + error);
        }
    }

    /** Queue in memory: the records in order, with attempts and reason, as the SQLite queue keeps them. */
    static class FakeQueue implements AccountingQueue {
        final Map<Long, QueuedRecord> rows = new LinkedHashMap<>();
        final List<String> events = new ArrayList<>();
        RuntimeException takeFails;

        void put(long seq, String transactionID, int attempts) {
            rows.put(seq, new QueuedRecord(seq, record(transactionID), attempts, null, RecordStatus.WAITING, null));
        }

        @Override
        public void add(AccountingRecord record) {
            throw new AssertionError("not used");
        }

        @Override
        public Optional<QueuedRecord> takeFirst() {
            if (takeFails != null) {
                throw takeFails;
            }
            return rows.values().stream().findFirst();
        }

        @Override
        public void delete(long seq) {
            events.add("delete " + seq);
            rows.remove(seq);
        }

        @Override
        public void markFailedAttempt(long seq, String rejectedReason) {
            events.add("failed " + seq + " " + rejectedReason);
            QueuedRecord q = rows.get(seq);
            rows.put(seq, new QueuedRecord(seq, q.record(), q.attempts() + 1, CLOCK.instant(),
                    rejectedReason == null ? q.status() : RecordStatus.REJECTED, rejectedReason));
        }

        @Override
        public void resend(String transactionID, String managerID, String reason) {
            throw new AssertionError("not used");
        }

        @Override
        public QueueStatus status() {
            throw new AssertionError("not used");
        }
    }

    private final List<Scheduled> scheduled = new ArrayList<>();
    private final List<String> sent = new ArrayList<>();
    private final List<Acknowledgement> answers = new ArrayList<>();
    private RuntimeException sendThrows;
    private ScheduledExecutorService executor;
    private boolean executorRefuses;
    private FakeQueue queue;
    private FailedAttemptLog log;
    private AccountingSender sender;

    static AccountingRecord record(String transactionID) {
        return new AccountingRecord(transactionID, "SALE", CLOCK.instant(), Money.ofCents(1_000), Money.ofCents(100),
                Money.ofCents(1_100), false, TenderType.CASH, null);
    }

    @BeforeEach
    void setUp() {
        executor = (ScheduledExecutorService) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {ScheduledExecutorService.class}, (proxy, method, args) -> {
                    if (method.getName().equals("schedule") && args[0] instanceof Runnable) {
                        if (executorRefuses) {
                            throw new RejectedExecutionException("shut down");
                        }
                        boolean[] cancelled = new boolean[1];
                        scheduled.add(new Scheduled((Runnable) args[0], (Long) args[1], (TimeUnit) args[2], cancelled));
                        return Proxy.newProxyInstance(getClass().getClassLoader(),
                                new Class<?>[] {ScheduledFuture.class}, (p, m, a) -> {
                                    if (m.getName().equals("cancel")) {
                                        cancelled[0] = true;
                                        return true;
                                    }
                                    return null;
                                });
                    }
                    throw new AssertionError("unexpected call of the executor: " + method.getName());
                });
        queue = new FakeQueue();
        log = new FailedAttemptLog();
        AccountingSystem system = r -> {
            sent.add(r.getTransactionID());
            if (sendThrows != null) {
                throw sendThrows;
            }
            return answers.isEmpty() ? Acknowledgement.received(r.getTransactionID()) : answers.remove(0);
        };
        sender = new AccountingSender(executor, queue, system, log, CLOCK);
    }

    /** Runs the task that is scheduled last, as the executor would after its delay. */
    private void runLast() {
        scheduled.get(scheduled.size() - 1).task().run();
    }

    private long lastDelayMillis() {
        return scheduled.get(scheduled.size() - 1).delay();
    }

    // TC-UC4-130: start schedules the first run at once with schedule (not a periodic task) and never sends itself (NFR-02, rule 5)
    @Test
    void TC_UC4_130_start_schedules_first_run_at_once() {
        queue.put(1, "T-1", 0);

        sender.start();

        assertEquals(1, scheduled.size());
        assertEquals(0, scheduled.get(0).delay());
        assertEquals(TimeUnit.MILLISECONDS, scheduled.get(0).unit());
        assertTrue(sent.isEmpty());
    }

    // TC-UC4-131: a second start does not double the chain of runs
    @Test
    void TC_UC4_131_second_start_does_nothing() {
        sender.start();
        sender.start();

        assertEquals(1, scheduled.size());
    }

    // TC-UC4-132: RECEIVED deletes the record and the next record goes at once (DR-12, FR-42)
    @Test
    void TC_UC4_132_received_deletes_record_and_next_goes_at_once() {
        queue.put(1, "T-1", 0);
        queue.put(2, "T-2", 0);
        sender.start();

        runLast();

        assertEquals(List.of("T-1"), sent);
        assertEquals(List.of("delete 1"), queue.events);
        assertEquals(0, lastDelayMillis());
        runLast();
        assertEquals(List.of("T-1", "T-2"), sent);               // in order, the sender never skips a record (IR-07)
        assertTrue(queue.rows.isEmpty());
        assertTrue(log.failed.isEmpty());
    }

    // TC-UC4-133: an empty queue sends nothing and looks again after the idle wait (5 s)
    @Test
    void TC_UC4_133_empty_queue_waits_and_looks_again() {
        sender.start();

        runLast();

        assertTrue(sent.isEmpty());
        assertEquals(5_000, lastDelayMillis());
        assertEquals(2, scheduled.size());
    }

    // TC-UC4-134: NOT_AVAILABLE keeps the record, adds one attempt, logs it and waits 5 s (IR-07, IR-10)
    @Test
    void TC_UC4_134_not_available_keeps_record_and_waits_5_seconds() {
        queue.put(1, "T-1", 0);
        answers.add(Acknowledgement.notAvailable());
        sender.start();

        runLast();

        assertEquals(List.of("failed 1 null"), queue.events);
        assertEquals(1, queue.rows.get(1L).attempts());
        assertEquals(5_000, lastDelayMillis());
        assertEquals(1, log.failed.size());
        assertTrue(log.failed.get(0).startsWith("Accounting System | 2026-12-09T10:00:00Z | NOT_AVAILABLE"));
    }

    // TC-UC4-135: the waits after repeated failures are 5 s, 10 s, 30 s, 60 s and then 5 min, always (AD-06)
    @Test
    void TC_UC4_135_waits_grow_and_the_last_one_repeats() {
        queue.put(1, "T-1", 0);
        for (int i = 0; i < 7; i++) {
            answers.add(Acknowledgement.notAvailable());
        }
        sender.start();

        List<Long> waits = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            runLast();
            waits.add(lastDelayMillis());
        }

        assertEquals(List.of(5_000L, 10_000L, 30_000L, 60_000L, 300_000L, 300_000L, 300_000L), waits);
        assertEquals(1, queue.rows.size());                      // never deleted
    }

    // TC-UC4-136: the record is finally RECEIVED after failures: it is deleted and the wait starts again
    @Test
    void TC_UC4_136_received_after_failures_deletes_and_resets_wait() {
        queue.put(1, "T-1", 0);
        queue.put(2, "T-2", 0);
        answers.add(Acknowledgement.notAvailable());
        answers.add(Acknowledgement.notAvailable());
        sender.start();

        runLast();
        runLast();
        assertEquals(10_000, lastDelayMillis());
        runLast();                                               // RECEIVED
        assertEquals(0, lastDelayMillis());
        assertEquals(List.of("T-1", "T-1", "T-1"), sent);
        answers.add(Acknowledgement.notAvailable());
        runLast();
        assertEquals(List.of("T-1", "T-1", "T-1", "T-2"), sent);
        assertEquals(5_000, lastDelayMillis());                  // a new record starts again at 5 s
    }

    // TC-UC4-137: REJECTED stays first with its reason, is logged and waits like an empty queue: no backoff (AD-06, IR-07, M-06)
    @Test
    void TC_UC4_137_rejected_stays_first_with_reason_and_waits_like_an_empty_queue() {
        queue.put(1, "T-1", 0);
        queue.put(2, "T-2", 0);
        answers.add(Acknowledgement.rejected("field tax not readable"));
        sender.start();

        runLast();

        assertEquals(List.of("failed 1 field tax not readable"), queue.events);
        assertEquals(RecordStatus.REJECTED, queue.rows.get(1L).status());
        assertEquals(5_000, lastDelayMillis());                  // the idle wait, not a step of the backoff
        assertTrue(log.failed.get(0).contains("REJECTED: field tax not readable"));
    }

    // TC-UC4-138: a rejected first record is not sent again and blocks the others, run after run (AD-06, IR-07)
    @Test
    void TC_UC4_138_rejected_first_record_is_not_sent_again_and_blocks_the_queue() {
        queue.put(1, "T-1", 1);
        queue.rows.put(1L, new QueuedRecord(1, record("T-1"), 1, CLOCK.instant(), RecordStatus.REJECTED, "bad field"));
        queue.put(2, "T-2", 0);
        sender.start();

        for (int i = 0; i < 4; i++) {
            runLast();
            assertEquals(5_000, lastDelayMillis());              // always the idle wait, never 10 s, 30 s...
        }

        assertTrue(sent.isEmpty());                              // neither T-1 nor T-2 was sent
        assertTrue(queue.events.isEmpty());                      // no attempt added, nothing deleted
        assertTrue(log.failed.isEmpty());
    }

    // TC-UC4-138b: after the store manager resends it (WAITING again, attempts 0) the record is sent and deleted, then the queue goes on
    @Test
    void TC_UC4_138b_resent_record_is_sent_again_and_the_queue_goes_on() {
        queue.rows.put(1L, new QueuedRecord(1, record("T-1"), 1, CLOCK.instant(), RecordStatus.REJECTED, "bad field"));
        queue.put(2, "T-2", 0);
        sender.start();
        runLast();
        assertTrue(sent.isEmpty());

        queue.rows.put(1L, new QueuedRecord(1, record("T-1"), 0, null, RecordStatus.WAITING, null));   // resend (AD-06)
        runLast();                                               // T-1 RECEIVED
        runLast();                                               // T-2

        assertEquals(List.of("T-1", "T-2"), sent);
        assertTrue(queue.rows.isEmpty());
    }

    // TC-UC4-139: the wait uses the attempts kept in the queue, so a restart goes on where it stopped
    @Test
    void TC_UC4_139_wait_follows_the_attempts_kept_in_the_queue() {
        queue.put(1, "T-1", 3);
        answers.add(Acknowledgement.notAvailable());
        sender.start();

        runLast();

        assertEquals(60_000, lastDelayMillis());                 // the 4 th failure of the record: 60 s
    }

    // TC-UC4-140: an exception in the queue or in the system does not end the chain; the type only is logged (rule 2, NFR-08)
    @Test
    void TC_UC4_140_exception_is_caught_and_chain_goes_on() {
        queue.put(1, "T-1", 0);
        sendThrows = new IllegalStateException("card 4111111111111111");
        sender.start();

        runLast();                                               // must not throw

        assertEquals(2, scheduled.size());
        assertEquals(5_000, lastDelayMillis());
        assertEquals(1, log.failed.size());
        assertTrue(log.failed.get(0).contains("IllegalStateException"));
        assertFalse(log.failed.get(0).contains("4111"));
        assertTrue(queue.rows.containsKey(1L));
        sendThrows = null;
        runLast();
        assertTrue(queue.rows.isEmpty());
    }

    // TC-UC4-141: an exception of the queue is caught too and the waits grow with the errors in a row
    @Test
    void TC_UC4_141_error_in_the_queue_is_caught_and_waits_grow() {
        queue.takeFails = new IllegalStateException("database locked");
        sender.start();

        runLast();
        assertEquals(5_000, lastDelayMillis());
        runLast();
        assertEquals(10_000, lastDelayMillis());
        queue.takeFails = null;
        runLast();                                               // a good run: idle wait again
        assertEquals(5_000, lastDelayMillis());
    }

    // TC-UC4-142: stop cancels the next run and nothing is scheduled afterwards; the records stay in the queue
    @Test
    void TC_UC4_142_stop_cancels_the_next_run() {
        queue.put(1, "T-1", 0);
        sender.start();

        sender.stop();
        assertTrue(scheduled.get(0).cancelled()[0]);
        scheduled.get(0).task().run();                           // a run that was already going ends without scheduling

        assertEquals(1, scheduled.size());
        assertEquals(1, queue.rows.size() + sent.size());
    }

    // TC-UC4-143: an executor that refuses (shut down) ends the chain quietly and is logged
    @Test
    void TC_UC4_143_executor_refuses_ends_the_chain() {
        sender.start();
        executorRefuses = true;

        runLast();                                               // must not throw

        assertEquals(1, log.failed.size());
        assertTrue(log.failed.get(0).contains("RejectedExecutionException"));
    }

    // TC-UC4-144: the waiting times and the idle wait can be configured (AD-06); bad values are refused
    @Test
    void TC_UC4_144_waiting_times_are_configurable() {
        AccountingSender custom = new AccountingSender(executor, queue, r -> Acknowledgement.notAvailable(), log, CLOCK,
                List.of(Duration.ofSeconds(1), Duration.ofSeconds(2)), Duration.ofMillis(250));
        queue.put(1, "T-1", 0);
        custom.start();

        runLast();
        assertEquals(1_000, lastDelayMillis());
        runLast();
        assertEquals(2_000, lastDelayMillis());
        runLast();
        assertEquals(2_000, lastDelayMillis());
        assertThrows(IllegalArgumentException.class, () -> new AccountingSender(executor, queue,
                r -> Acknowledgement.notAvailable(), log, CLOCK, List.of(), Duration.ZERO));
        assertThrows(NullPointerException.class, () -> new AccountingSender(null, queue,
                r -> Acknowledgement.notAvailable(), log, CLOCK));
    }
}
