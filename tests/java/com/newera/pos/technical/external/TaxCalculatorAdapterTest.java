package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.TaxRequest;
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaxCalculatorAdapterTest {

    private final TaxCalculatorStub stub = new TaxCalculatorStub();
    private final RecordingEventLog log = new RecordingEventLog();
    private final TaxCalculatorAdapter adapter = new TaxCalculatorAdapter(stub, log, Duration.ofMillis(200));

    private final TaxRequest request = new TaxRequest("R1-T0001", TaxRequest.Type.SALE, LocalDate.of(2026, 12, 3),
            List.of(new TaxRequest.Line("P-1001", 1, Money.ofCents(8999))));

    @Test
    void passesTheAnswerOfTheTaxCalculator() {
        TaxResult result = adapter.calculateTax(request);

        assertEquals(TaxResult.Status.OK, result.status());
        assertEquals(Money.ofCents(742), result.totalTax());
        assertTrue(log.failedAttempts.isEmpty());
    }

    @Test
    void answersNotAvailableAfterTheTimeout() {
        stub.setDelay(Duration.ofSeconds(2));

        TaxResult result = adapter.calculateTax(request);

        assertEquals(TaxResult.Status.NOT_AVAILABLE, result.status());
        assertEquals(List.of("Tax Calculator: timeout after 200 ms"), log.failedAttempts);
    }

    @Test
    void answersNotAvailableWhenTheTaxCalculatorIsOffline() {
        stub.setOffline(true);

        TaxResult result = adapter.calculateTax(request);

        assertEquals(TaxResult.Status.NOT_AVAILABLE, result.status());
        assertEquals(1, log.failedAttempts.size());
    }

    @Test
    void usesTheTimeoutOfIr05ByDefault() {
        assertEquals(Duration.ofSeconds(5), TaxCalculatorAdapter.TIMEOUT);
    }
}
