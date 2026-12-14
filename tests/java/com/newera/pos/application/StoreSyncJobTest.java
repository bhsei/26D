package com.newera.pos.application;

import static com.newera.pos.application.Uc4Fakes.answers;
import static com.newera.pos.application.Uc4Fakes.fake;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.Uc4Fakes.RecordingLog;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.SyncResult;
import com.newera.pos.technical.logging.EventLog;
import com.newera.pos.technical.logging.MemorySystemStatusBoard;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of StoreSyncJob (UC4 Start Up, AD-05, NFR-02): the schedule, the protection of every run against a
 * Throwable, the log of NOT_AVAILABLE and FAILED (IR-10) and shutdown. The executor is a fake that records the
 * schedule and lets the test run the tasks by hand; no thread and no waiting.
 */
class StoreSyncJobTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);

    /** What one call of scheduleWithFixedDelay gave to the executor. */
    record Scheduled(Runnable task, long initialDelay, long delay, TimeUnit unit, boolean[] cancelled) { }

    /** EventLog that keeps the failed attempts in memory (IR-10). */
    static class FailedAttemptLog extends RecordingLog {
        final List<String> failed = new ArrayList<>();
        boolean breaks;

        @Override
        public synchronized void logFailedAttempt(String system, Instant time, String error) {
            if (breaks) {
                throw new IllegalStateException("log broken");
            }
            failed.add(system + " | " + time + " | " + error);
        }
    }

    /** AccountingSender that counts the starts. */
    static class CountingSender extends AccountingSender {
        int starts;
        int stops;
        boolean fails;

        CountingSender() {
            super(fake(ScheduledExecutorService.class, answers()),
                    fake(com.newera.pos.application.interfaces.AccountingQueue.class, answers()),
                    fake(com.newera.pos.application.interfaces.AccountingSystem.class, answers()),
                    new EventLog(), Clock.systemUTC());
        }

        @Override
        public void stop() {
            stops++;
        }

        @Override
        public void start() {
            starts++;
            if (fails) {
                throw new IllegalStateException("sender broken");
            }
        }
    }

    private final List<Scheduled> scheduled = new ArrayList<>();
    private final List<String> calls = new ArrayList<>();
    private SyncResult downAnswer;
    private SyncResult upAnswer;
    private RuntimeException downThrows;
    private Error upThrows;
    private ScheduledExecutorService executor;
    private StoreDatabaseSync sync;
    private FailedAttemptLog log;
    private CountingSender sender;
    private MemorySystemStatusBoard board;

    @BeforeEach
    void setUp() {
        downAnswer = SyncResult.ok(3);
        upAnswer = SyncResult.ok(1);
        executor = (ScheduledExecutorService) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {ScheduledExecutorService.class}, (proxy, method, args) -> {
                    if (method.getName().equals("scheduleWithFixedDelay")) {
                        boolean[] cancelled = new boolean[1];
                        scheduled.add(new Scheduled((Runnable) args[0], (Long) args[1], (Long) args[2],
                                (TimeUnit) args[3], cancelled));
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
        sync = fake(StoreDatabaseSync.class, answers(
                "copyMasterDataDown", a -> {
                    calls.add("down");
                    if (downThrows != null) {
                        throw downThrows;
                    }
                    return downAnswer;
                },
                "sendWaitingRecordsUp", a -> {
                    calls.add("up");
                    if (upThrows != null) {
                        throw upThrows;
                    }
                    return upAnswer;
                }));
        log = new FailedAttemptLog();
        sender = new CountingSender();
        board = new MemorySystemStatusBoard();
    }

    private StoreSyncJob job() {
        return new StoreSyncJob(executor, sync, sender, log, CLOCK, board);
    }

    // TC-UC4-110: start schedules the copy down and the sending up with a fixed DELAY, not a fixed rate (AD-05, rules 1, 3)
    @Test
    void TC_UC4_110_start_schedules_both_jobs_with_fixed_delay() {
        job().start();

        assertEquals(2, scheduled.size());
        Scheduled copy = scheduled.get(0);
        assertEquals(0, copy.initialDelay());                  // at start-up
        assertEquals(5, copy.delay());
        assertEquals(TimeUnit.MINUTES, copy.unit());
        Scheduled send = scheduled.get(1);
        assertEquals(0, send.initialDelay());
        assertEquals(1, send.delay());
        assertEquals(TimeUnit.MINUTES, send.unit());
        assertTrue(calls.isEmpty());                           // start never runs a job itself (NFR-02)
    }

    // TC-UC4-111: start also starts the accounting sender, once (FR-42)
    @Test
    void TC_UC4_111_start_starts_the_accounting_sender() {
        job().start();

        assertEquals(1, sender.starts);
    }

    // TC-UC4-112: a second start does not double the jobs
    @Test
    void TC_UC4_112_second_start_does_nothing() {
        StoreSyncJob job = job();
        job.start();
        job.start();

        assertEquals(2, scheduled.size());
        assertEquals(1, sender.starts);
    }

    // TC-UC4-113: each scheduled task calls its own operation of the store database
    @Test
    void TC_UC4_113_tasks_call_the_store_database() {
        job().start();

        scheduled.get(0).task().run();
        scheduled.get(1).task().run();

        assertEquals(List.of("down", "up"), calls);
        assertTrue(log.failed.isEmpty());                      // OK is not logged
    }

    // TC-UC4-114: NOT_AVAILABLE is logged as a failed communication (IR-10) and the task ends normally
    @Test
    void TC_UC4_114_not_available_is_logged_and_task_ends() {
        downAnswer = SyncResult.notAvailable("no connection");
        job().start();

        scheduled.get(0).task().run();

        assertEquals(1, log.failed.size());
        assertTrue(log.failed.get(0).contains("NOT_AVAILABLE: no connection"));
        assertTrue(log.failed.get(0).contains("2026-12-09T10:00:00Z"));
    }

    // TC-UC4-115: FAILED is logged and the task ends normally; the next run is the scheduler's (IR-10)
    @Test
    void TC_UC4_115_failed_is_logged_and_task_ends() {
        upAnswer = SyncResult.failed(2, "record refused");
        job().start();

        scheduled.get(1).task().run();

        assertEquals(1, log.failed.size());
        assertTrue(log.failed.get(0).contains("FAILED: record refused"));
    }

    // TC-UC4-116: an exception does not leave the task (it would cancel the later runs) and is logged without its message (rule 2, NFR-08)
    @Test
    void TC_UC4_116_exception_is_caught_and_logged() {
        downThrows = new IllegalStateException("password=secret");
        job().start();

        scheduled.get(0).task().run();                         // must not throw

        assertEquals(1, log.failed.size());
        assertTrue(log.failed.get(0).contains("IllegalStateException"));
        assertFalse(log.failed.get(0).contains("secret"));
    }

    // TC-UC4-117: an Error is caught too (every Throwable, rule 2) and the next run still works
    @Test
    void TC_UC4_117_error_is_caught_and_next_run_works() {
        upThrows = new AssertionError("broken");
        job().start();

        scheduled.get(1).task().run();
        upThrows = null;
        scheduled.get(1).task().run();

        assertEquals(List.of("up", "up"), calls);
        assertEquals(1, log.failed.size());
    }

    // TC-UC4-118: a log that fails does not stop the task either
    @Test
    void TC_UC4_118_failing_log_does_not_stop_the_task() {
        downAnswer = SyncResult.notAvailable("no connection");
        log.breaks = true;
        job().start();

        scheduled.get(0).task().run();                         // must not throw

        assertEquals(List.of("down"), calls);
    }

    // TC-UC4-119: a sender that fails to start does not stop the sync jobs, which are already scheduled
    @Test
    void TC_UC4_119_sender_failure_does_not_stop_start() {
        sender.fails = true;

        job().start();

        assertEquals(2, scheduled.size());
        assertEquals(1, log.failed.size());
        assertTrue(log.failed.get(0).contains("IllegalStateException"));
    }

    // TC-UC4-120: shutdown cancels the jobs of this class and a new start schedules them again (rule 8)
    @Test
    void TC_UC4_120_shutdown_cancels_the_jobs() {
        StoreSyncJob job = job();
        job.start();

        job.shutdown();

        assertTrue(scheduled.get(0).cancelled()[0]);
        assertTrue(scheduled.get(1).cancelled()[0]);
        assertEquals(1, sender.stops);                         // the next run of the accounting sender is cancelled too
        job.start();
        assertEquals(4, scheduled.size());
    }

    // TC-UC4-121: the constructor refuses a missing dependency
    @Test
    void TC_UC4_121_missing_dependency_is_refused() {
        assertNotNull(job());
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> new StoreSyncJob(null, sync, sender, log, CLOCK, board));
    }

    // TC-UC4-122: every run reports the store database to the board: reachable for OK and FAILED, not reachable for NOT_AVAILABLE or an error (NFR-15)
    @Test
    void TC_UC4_122_runs_report_the_store_database_to_the_board() {
        job().start();

        scheduled.get(0).task().run();
        assertTrue(board.last("Store database").orElseThrow().available());

        downAnswer = SyncResult.notAvailable("no connection");
        scheduled.get(0).task().run();
        assertFalse(board.last("Store database").orElseThrow().available());
        assertEquals(CLOCK.instant(), board.last("Store database").orElseThrow().lastSuccess());   // the last good call is kept

        upAnswer = SyncResult.failed(1, "record refused");              // the store answered: it is reachable
        scheduled.get(1).task().run();
        assertTrue(board.last("Store database").orElseThrow().available());

        downThrows = new IllegalStateException("boom");
        scheduled.get(0).task().run();
        assertFalse(board.last("Store database").orElseThrow().available());
    }
}
