package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.Acknowledgement;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.AccountingRecord;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountingSystemStubTest {

    private final AccountingSystemStub stub = new AccountingSystemStub();

    static AccountingRecord record(String transactionID) {
        return new AccountingRecord(transactionID, "SALE", Instant.parse("2026-12-11T10:00:00Z"), Money.ofCents(1000),
                Money.ofCents(83), Money.ofCents(1083), false, TenderType.CASH, null);
    }

    @Test
    void acceptsTheSameTransactionTwiceAndKeepsItOnce() {
        assertEquals(Acknowledgement.received("R01-000001"), stub.send(record("R01-000001")));
        assertEquals(Acknowledgement.received("R01-000001"), stub.send(record("R01-000001")));

        assertEquals(1, stub.receivedRecords().size());
    }

    @Test
    void rejectsAMarkedTransactionWithItsReason() {
        stub.reject("R01-000002", "field tax not readable");

        assertEquals(Acknowledgement.rejected("field tax not readable"), stub.send(record("R01-000002")));
        assertTrue(stub.receivedRecords().isEmpty());
    }
}
