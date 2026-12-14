package com.newera.pos.application;

import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.SyncResult;
import com.newera.pos.application.interfaces.SystemStatusBoard;
import com.newera.pos.technical.logging.EventLog;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * StoreSyncJob: the periodic background jobs of UC4 Start Up (AD-05, DR-04, DR-13, NFR-02).
 * It copies the master data down from the store database at start-up and every 5 minutes, sends the waiting records
 * up every minute, and starts the {@link AccountingSender}.
 *
 * <p>Rules of the team (Borja):
 * <ul>
 *   <li>scheduleWithFixedDelay, never scheduleAtFixedRate: a slow run is never followed by a second run at once;</li>
 *   <li>every {@code Throwable} of a task is caught and logged, so one failure never stops the next runs;</li>
 *   <li>NOT_AVAILABLE and FAILED are logged (IR-10) and the job waits for its next run: nothing is lost, the records
 *       stay in store_sync_list;</li>
 *   <li>the {@link ScheduledExecutorService} is created by the wiring (at least 2 threads, daemon threads) and shared:
 *       this class never creates or shuts it down; {@link #shutdown()} only cancels the jobs of this class.</li>
 * </ul>
 */
public class StoreSyncJob {

    /** The name of the store database in the log of failed communications (IR-10). */
    static final String STORE_DATABASE = "Store database";

    /** Minutes between two copies of the master data (the end of one run to the start of the next). */
    static final long COPY_DELAY_MINUTES = 5;
    /** Minutes between two sendings of the waiting records. */
    static final long SEND_DELAY_MINUTES = 1;

    private final ScheduledExecutorService executor;
    private final StoreDatabaseSync sync;
    private final AccountingSender accountingSender;
    private final EventLog log;
    private final Clock clock;
    private final SystemStatusBoard board;

    private final List<ScheduledFuture<?>> jobs = new ArrayList<>();
    private boolean started;

    public StoreSyncJob(ScheduledExecutorService executor, StoreDatabaseSync sync, AccountingSender accountingSender,
                        EventLog log, Clock clock,
                        SystemStatusBoard board) {
        this.executor = Objects.requireNonNull(executor);
        this.sync = Objects.requireNonNull(sync);
        this.accountingSender = Objects.requireNonNull(accountingSender);
        this.log = Objects.requireNonNull(log);
        this.clock = Objects.requireNonNull(clock);
        this.board = Objects.requireNonNull(board);
    }

    /**
     * Schedules the jobs and returns at once: it never waits for a run (NFR-02). The first copy of the master data
     * starts at once (start-up); the first sending of the waiting records also starts at once (FR-42).
     * A second call does nothing, so the jobs are never doubled.
     */
    public synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        jobs.add(executor.scheduleWithFixedDelay(
                () -> runSafely("copy of the master data", sync::copyMasterDataDown),
                0, COPY_DELAY_MINUTES, TimeUnit.MINUTES));
        jobs.add(executor.scheduleWithFixedDelay(
                () -> runSafely("sending of the waiting records", sync::sendWaitingRecordsUp),
                0, SEND_DELAY_MINUTES, TimeUnit.MINUTES));
        try {
            accountingSender.start();                  // schedules its own retries on the same executor (AD-06)
        } catch (Throwable t) {
            logProblem("accounting sender", "start failed: " + t.getClass().getSimpleName());
        }
    }

    /**
     * Cancels the periodic jobs of this class and the next run of the accounting sender (a run that is in progress ends normally). The shared executor is not
     * shut down here: it belongs to the wiring, which uses daemon threads and shuts it down at the end of the program.
     */
    public synchronized void shutdown() {
        for (ScheduledFuture<?> job : jobs) {
            job.cancel(false);
        }
        try {
            accountingSender.stop();
        } catch (Throwable t) {
            logProblem("accounting sender", "stop failed: " + t.getClass().getSimpleName());
        }
        jobs.clear();
        started = false;
    }

    /**
     * One run of a job. Nothing leaves this method: a Throwable would cancel the later runs of a scheduled task.
     * Only the name of the step, the type of the error and the message of the store database are logged (NFR-08).
     */
    private void runSafely(String what, Supplier<SyncResult> job) {
        try {
            SyncResult result = job.get();
            // FAILED means that the store database answered and refused a record: it is reachable (system_interfaces.md §3.8)
            reportStoreDatabase(result != null && result.status() != SyncResult.Status.NOT_AVAILABLE);
            if (result == null) {
                logProblem(what, "no answer");
            } else if (!result.isOk()) {
                // IR-10: NOT_AVAILABLE or FAILED; the job waits for its next run
                logProblem(what, result.status() + (result.message() == null ? "" : ": " + result.message()));
            }
        } catch (Throwable t) {
            reportStoreDatabase(false);
            logProblem(what, "error " + t.getClass().getSimpleName());
        }
    }

    /** The status of the store database for getSystemStatus(); it must not stop the job either. */
    private void reportStoreDatabase(boolean reachable) {
        try {
            board.report(STORE_DATABASE, reachable, clock.instant());
        } catch (Throwable ignored) {
            // nothing else can be done here
        }
    }

    /** Writes to the log of failed communications; a failure of the log itself must not stop the job either. */
    private void logProblem(String what, String error) {
        try {
            log.logFailedAttempt(STORE_DATABASE + " (" + what + ")", clock.instant(), error);
        } catch (Throwable ignored) {
            // nothing else can be done here
        }
    }
}
