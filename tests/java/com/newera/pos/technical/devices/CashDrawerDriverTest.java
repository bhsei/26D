package com.newera.pos.technical.devices;

import com.newera.pos.application.interfaces.DrawerReason;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.technical.logging.EventLog;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CashDrawerDriverTest {

    private static final Instant NOW = Instant.parse("2026-12-08T14:00:00Z");

    /** EventLog that keeps the drawer openings in memory. */
    private static class RecordingLog extends EventLog {
        final List<String> openings = new ArrayList<>();

        @Override
        public void logDrawerOpening(Instant time, String employeeID, DrawerReason reason) {
            openings.add(time + " " + employeeID + " " + reason);
        }
    }

    private final RecordingLog log = new RecordingLog();
    private final CashDrawerDriver drawer = new CashDrawerDriver(log, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void opensAndLogsTheOpening() {
        assertEquals(DrawerStatus.OPENED, drawer.open(DrawerReason.CASH_PAYMENT, "E-100"));
        assertEquals(List.of("2026-12-08T14:00:00Z E-100 CASH_PAYMENT"), log.openings);
    }

    @Test
    void answersErrorWhenTheDrawerIsJammed() {
        drawer.setJammed(true);

        assertEquals(DrawerStatus.ERROR, drawer.open(DrawerReason.OPENING_COUNT, "E-100"));
        assertTrue(log.openings.isEmpty());
    }
}
