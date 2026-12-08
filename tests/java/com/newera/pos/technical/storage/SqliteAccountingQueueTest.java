package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.QueuedRecord;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.RecordStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteAccountingQueueTest {

    private SqliteDatabase db;
    private SqliteAccountingQueue queue;

    @BeforeEach
    void setUp() {
        db = LocalTestDb.withTestData();
        queue = new SqliteAccountingQueue(db);
    }

    private static AccountingRecord record(String id, String authorizationCode) {
        return new AccountingRecord(id, "SALE", Instant.parse("2026-12-03T10:00:00Z"), Money.ofCents(1000), Money.ofCents(83),
                Money.ofCents(1083), true, TenderType.CREDIT_CARD, authorizationCode);
    }

    private void saveTransaction(String id) {
        db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT INTO pos_transaction (transaction_id, type, session_id, created_at, subtotal_cents, tax_cents, total_cents,"
                        + " is_complete, tax_to_correct) VALUES (?, 'SALE', 'R01-S0001', '2026-12-03T10:00:00Z', 1000, 83, 1083, 1, 1)",
                id));
    }

    @Test
    void theFirstRecordIsTheOneWithTheLowestSequenceNumber() {
        QueuedRecord first = queue.takeFirst().orElseThrow();
        assertEquals("R01-000001", first.record().getTransactionID());
        assertEquals(Money.ofCents(13476), first.record().getTotal());
        assertEquals(TenderType.CASH, first.record().getTender());
        assertEquals(RecordStatus.WAITING, first.status());
        assertEquals(0, first.attempts());
        assertNull(first.lastAttemptAt());
    }

    @Test
    void takeFirstDoesNotRemoveTheRecord() {
        queue.takeFirst();
        queue.takeFirst();
        assertEquals(2, queue.status().waiting());
    }

    @Test
    void addsARecordAfterTheOthersAndKeepsAllItsFields() {
        saveTransaction("R01-000003");
        AccountingRecord added = record("R01-000003", "AUTH \"42\"\\x");
        queue.add(added);
        assertNotNull(added.getQueuedAt());
        queue.delete(queue.takeFirst().orElseThrow().seq());
        queue.delete(queue.takeFirst().orElseThrow().seq());
        AccountingRecord read = queue.takeFirst().orElseThrow().record();
        assertEquals("R01-000003", read.getTransactionID());
        assertEquals("SALE", read.getType());
        assertEquals(Instant.parse("2026-12-03T10:00:00Z"), read.getDateTime());
        assertEquals(Money.ofCents(1000), read.getSubtotal());
        assertEquals(Money.ofCents(83), read.getTax());
        assertEquals(Money.ofCents(1083), read.getTotal());
        assertTrue(read.isTaxToBeCorrected());
        assertEquals(TenderType.CREDIT_CARD, read.getTender());
        assertEquals("AUTH \"42\"\\x", read.getAuthorizationCode());
    }

    @Test
    void aTransactionHasOnlyOneRecord() {
        assertThrows(Exception.class, () -> queue.add(record("R01-000001", null)));
        assertEquals(2, queue.status().waiting());
    }

    @Test
    void aRecordOfAnUnknownTransactionIsRefused() {
        assertThrows(Exception.class, () -> queue.add(record("R01-007777", null)));
    }

    @Test
    void deleteRemovesTheRecordAfterRECEIVED() {
        long seq = queue.takeFirst().orElseThrow().seq();
        queue.delete(seq);
        assertEquals("R01-000002", queue.takeFirst().orElseThrow().record().getTransactionID());
    }

    @Test
    void aFailedAttemptCountsTheAttemptAndKeepsTheRecordWaiting() {
        long seq = queue.takeFirst().orElseThrow().seq();
        queue.markFailedAttempt(seq, null);
        queue.markFailedAttempt(seq, null);
        QueuedRecord first = queue.takeFirst().orElseThrow();
        assertEquals(2, first.attempts());
        assertNotNull(first.lastAttemptAt());
        assertEquals(RecordStatus.WAITING, first.status());
    }

    @Test
    void aRefusedRecordStaysFirstWithItsReasonAndBlocksTheOthers() {
        long seq = queue.takeFirst().orElseThrow().seq();
        queue.markFailedAttempt(seq, "tax code unknown");
        QueuedRecord first = queue.takeFirst().orElseThrow();
        assertEquals(RecordStatus.REJECTED, first.status());
        assertEquals("tax code unknown", first.rejectedReason());
        assertEquals(RecordStatus.REJECTED, first.record().getStatus());
        assertEquals("R01-000001", first.record().getTransactionID());
        QueueStatus status = queue.status();
        assertTrue(status.firstRejected());
        assertEquals("tax code unknown", status.rejectedReason());
        assertEquals("R01-000001", status.firstTransactionID());
        assertEquals(2, status.waiting());
    }

    @Test
    void aFailedAttemptOfAnUnknownRecordIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> queue.markFailedAttempt(999, null));
    }

    @Test
    void resendKeepsThePlaceAuditsTheCorrectionAndSetsTheRecordWaitingAgain() {
        long seq = queue.takeFirst().orElseThrow().seq();
        queue.markFailedAttempt(seq, "tax code unknown");
        queue.resend("R01-000001", "E-200", "tax code corrected by the accountant");
        QueuedRecord first = queue.takeFirst().orElseThrow();
        assertEquals(seq, first.seq());
        assertEquals(RecordStatus.WAITING, first.status());
        assertEquals(0, first.attempts());
        assertNull(first.rejectedReason());
        assertFalse(queue.status().firstRejected());
        assertEquals("E-200", LocalTestDb.text(db, "SELECT corrected_by FROM accounting_correction WHERE transaction_id = 'R01-000001'"));
        assertEquals("tax code unknown", LocalTestDb.text(db,
                "SELECT rejected_reason FROM accounting_correction WHERE transaction_id = 'R01-000001'"));
        assertTrue(LocalTestDb.text(db, "SELECT old_payload FROM accounting_correction").contains("R01-000001"));
    }

    @Test
    void onlyTheRefusedFirstRecordCanBeSentAgain() {
        assertThrows(IllegalStateException.class, () -> queue.resend("R01-000001", "E-200", "not refused"));
        long seq = queue.takeFirst().orElseThrow().seq();
        queue.markFailedAttempt(seq, "refused");
        assertThrows(IllegalStateException.class, () -> queue.resend("R01-000002", "E-200", "not the first"));
        assertEquals(0, LocalTestDb.count(db, "SELECT count(*) FROM accounting_correction"));
    }

    @Test
    void statusOfTheQueueGivesTheNumberAndTheAgeOfTheOldest() {
        QueueStatus status = queue.status();
        assertEquals(2, status.waiting());
        assertEquals(Instant.parse("2026-12-03T08:15:31Z"), status.oldestQueuedAt());
        assertFalse(status.firstRejected());
        assertEquals("R01-000001", status.firstTransactionID());
    }

    @Test
    void anEmptyQueueHasNoOldestRecord() {
        QueueStatus status = new SqliteAccountingQueue(LocalTestDb.empty()).status();
        assertEquals(0, status.waiting());
        assertNull(status.oldestQueuedAt());
        assertTrue(new SqliteAccountingQueue(LocalTestDb.empty()).takeFirst().isEmpty());
    }
}
