package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.Acknowledgement;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.technical.external.stub.AccountingSystemStub;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountingSystemAdapterTest {

    private final AccountingSystemStub stub = new AccountingSystemStub();
    private final RecordingEventLog log = new RecordingEventLog();
    private final AccountingSystemAdapter adapter = new AccountingSystemAdapter(stub, log, Duration.ofMillis(200));

    private final AccountingRecord record = new AccountingRecord("R01-000001", "SALE", Instant.parse("2026-12-11T10:00:00Z"),
            Money.ofCents(1000), Money.ofCents(83), Money.ofCents(1083), false, TenderType.CASH, null);

    @Test
    void answersNotAvailableAfterTheTimeout() {
        stub.setDelay(Duration.ofSeconds(2));

        assertEquals(Acknowledgement.notAvailable(), adapter.send(record));
        assertEquals(List.of("Accounting System: timeout after 200 ms"), log.failedAttempts);
    }

    @Test
    void aRecordWithoutAnswerIsReceivedAtTheRetry() {
        // TC-UC4-103: the stub acknowledges the record only after a retry.
        stub.failNextSends(1);

        assertEquals(Acknowledgement.Status.NOT_AVAILABLE, adapter.send(record).status());
        assertEquals(Acknowledgement.received("R01-000001"), adapter.send(record));
        assertEquals(1, log.failedAttempts.size());
    }
}
