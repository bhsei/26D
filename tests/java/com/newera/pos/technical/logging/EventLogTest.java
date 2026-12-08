package com.newera.pos.technical.logging;

import com.newera.pos.application.interfaces.DrawerReason;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EventLogTest {

    private static final Instant TIME = Instant.parse("2026-12-08T09:30:00Z");

    @Test
    void writesAFailedAttemptWithTheSystemTheTimeAndTheError() {
        assertEquals("Failed attempt: Tax Calculator at 2026-12-08T09:30:00Z: timeout after 5000 ms",
                EventLog.failedAttemptText("Tax Calculator", TIME, "timeout after 5000 ms"));
    }

    @Test
    void writesADrawerOpeningWithTheEmployeeAndTheReason() {
        String text = EventLog.drawerOpeningText(TIME, "E-100", DrawerReason.OPENING_COUNT);

        assertEquals("Cash drawer opened at 2026-12-08T09:30:00Z by E-100, reason OPENING_COUNT", text);
    }

    @Test
    void writesAWarningWithOrWithoutDetails() {
        assertEquals("Warning: catalog file rejected (price missing on line 4)",
                EventLog.warningText("catalog file rejected", "price missing on line 4"));
        assertEquals("Warning: catalog file rejected", EventLog.warningText("catalog file rejected", null));
    }

    @Test
    void masksAPossibleCardNumber() {
        String text = EventLog.failedAttemptText("Payment Service", TIME, "error for card 4111111111111111");

        assertFalse(text.contains("4111111111111111"));
        assertEquals("Failed attempt: Payment Service at 2026-12-08T09:30:00Z: error for card ****", text);
    }

    @Test
    void doesNotMaskShortNumbers() {
        assertEquals("Failed attempt: HR System at 2026-12-08T09:30:00Z: timeout after 5000 ms",
                EventLog.failedAttemptText("HR System", TIME, "timeout after 5000 ms"));
    }

    @Test
    void logsWithoutError() {
        EventLog log = new EventLog();

        assertDoesNotThrow(() -> {
            log.logWarning("test warning", "details");
            log.logDrawerOpening(TIME, "E-100", DrawerReason.OPENING_COUNT);
            log.logFailedAttempt("HR System", TIME, "offline");
        });
    }
}
