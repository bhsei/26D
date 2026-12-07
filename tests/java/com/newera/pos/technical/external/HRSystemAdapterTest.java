package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeListResult;
import com.newera.pos.technical.external.stub.HRSystemStub;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HRSystemAdapterTest {

    private final HRSystemStub stub = new HRSystemStub();
    private final RecordingEventLog log = new RecordingEventLog();
    private final HRSystemAdapter adapter = new HRSystemAdapter(stub, log, Duration.ofMillis(200));

    @Test
    void passesTheAnswerOfTheHrSystem() {
        assertEquals(EmployeeCheck.Status.VALID, adapter.checkEmployee("E-100", "1234").status());
        assertEquals(EmployeeListResult.Status.OK, adapter.employeeList().status());
        assertTrue(log.failedAttempts.isEmpty());
    }

    @Test
    void answersNotAvailableAfterTheTimeout() {
        stub.setDelay(Duration.ofSeconds(2));

        EmployeeCheck check = adapter.checkEmployee("E-100", "1234");

        assertEquals(EmployeeCheck.notAvailable("E-100"), check);
        assertEquals(List.of("HR System: timeout after 200 ms"), log.failedAttempts);
    }

    @Test
    void answersNotAvailableWhenTheHrSystemIsOffline() {
        stub.setOffline(true);

        assertEquals(EmployeeListResult.Status.NOT_AVAILABLE, adapter.employeeList().status());
        assertEquals(1, log.failedAttempts.size());
    }

    @Test
    void neverLogsThePin() {
        stub.setOffline(true);

        adapter.checkEmployee("E-100", "1234");

        assertFalse(log.failedAttempts.get(0).contains("1234"));
    }

    @Test
    void usesTheTimeoutOfIr09ByDefault() {
        assertEquals(Duration.ofSeconds(5), HRSystemAdapter.TIMEOUT);
    }
}
