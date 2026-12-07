package com.newera.pos.technical.external.stub;

import java.time.Duration;

/**
 * Behaviour shared by the stubs of the external systems (DC-01): a stub can be made slow, to test the
 * timeout of its adapter (AD-07), or offline, to test the fallback of the handler (SRS §3.1.3).
 */
abstract class SimulatedSystem {

    private volatile Duration delay = Duration.ZERO;
    private volatile boolean offline;

    /** Every answer comes after this delay (to go past the timeout of the adapter). */
    public void setDelay(Duration delay) {
        this.delay = delay;
    }

    /** An offline system answers with an error, as a lost connection. */
    public void setOffline(boolean offline) {
        this.offline = offline;
    }

    protected void simulateNetwork() {
        if (!delay.isZero()) {
            try {
                Thread.sleep(delay.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("call interrupted", e);
            }
        }
        if (offline) {
            throw new IllegalStateException(getClass().getSimpleName() + " is offline");
        }
    }
}
