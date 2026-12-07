package com.newera.pos.domain.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Transaction;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of CashierSession (Contracts 16, 19, 20, 21 and 29). A transaction of the tests is a small subclass
 * of Transaction with a fixed amount of cash received and refunded: the real ones are written by UC1, UC2, UC3, UC5.
 */
class CashierSessionTest {

    static final Instant START = Instant.parse("2026-12-08T09:00:00Z");
    static final Instant END = Instant.parse("2026-12-08T17:00:00Z");
    static final Employee CASHIER = new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true);
    static final Employee MANAGER = new Employee("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true);

    /** A transaction with known cash amounts. */
    static class CashTransaction extends Transaction {
        private final Money received;
        private final Money refunded;

        CashTransaction(boolean complete, long receivedCents, long refundedCents) {
            this.received = Money.ofCents(receivedCents);
            this.refunded = Money.ofCents(refundedCents);
            setComplete(complete);
        }

        @Override
        public Money cashReceived() {
            return received;
        }

        @Override
        public Money cashRefunded() {
            return refunded;
        }
    }

    /** An open session with 100.00 of opening cash. */
    static CashierSession newSession() {
        return new CashierSession("R-01-S1", CASHIER, START, Money.ofCents(10_000));
    }

    // TC-UC4-60: a session with no transaction has no open transaction
    @Test
    void TC_UC4_60_no_transaction_means_nothing_open() {
        assertFalse(newSession().hasOpenTransaction());
    }

    // TC-UC4-61: a transaction that is not complete is open; when it is completed or removed, the session can close (FR-60)
    @Test
    void TC_UC4_61_incomplete_transaction_is_open() {
        CashierSession session = newSession();
        CashTransaction sale = new CashTransaction(false, 0, 0);
        session.addTransaction(sale);

        assertTrue(session.hasOpenTransaction());

        session.removeTransaction(sale);                       // a cancelled sale is not part of the session
        assertFalse(session.hasOpenTransaction());

        session.addTransaction(new CashTransaction(true, 500, 0));
        assertFalse(session.hasOpenTransaction());
    }

    // TC-UC4-62: expected cash = opening cash + cash received - cash refunded, over all transactions (FR-62)
    @Test
    void TC_UC4_62_expected_cash_adds_receipts_and_subtracts_refunds() {
        CashierSession session = newSession();
        session.addTransaction(new CashTransaction(true, 2_500, 0));      // a sale paid in cash
        session.addTransaction(new CashTransaction(true, 0, 800));        // a cash refund
        session.addTransaction(new CashTransaction(true, 0, 0));          // a card sale: no cash

        assertEquals(Money.ofCents(10_000 + 2_500 - 800), session.expectedCash());
    }

    // TC-UC4-63: recordClosingCash stores the amount and gives expected cash and difference (Contract 20)
    @Test
    void TC_UC4_63_record_closing_cash_gives_expected_and_difference() {
        CashierSession session = newSession();
        session.addTransaction(new CashTransaction(true, 2_500, 0));

        CashCount count = session.recordClosingCash(Money.ofCents(12_300));

        assertEquals(Money.ofCents(12_500), count.expected());
        assertEquals(Money.ofCents(-200), count.difference());            // 2.00 missing
        assertEquals(Money.ofCents(12_300), session.getClosingCash());
        assertEquals(Money.ofCents(-200), session.getDifference());
    }

    // TC-UC4-64: a closing cash entered before is replaced (Contract 20)
    @Test
    void TC_UC4_64_closing_cash_can_be_entered_again() {
        CashierSession session = newSession();
        session.recordClosingCash(Money.ofCents(9_000));

        CashCount second = session.recordClosingCash(Money.ofCents(10_000));

        assertEquals(Money.ZERO, second.difference());
        assertEquals(Money.ofCents(10_000), session.getClosingCash());
    }

    // TC-UC4-65: a difference of exactly 5.00 (shortage or surplus) is not reviewed; the limit is "larger than" (BR-17)
    @Test
    void TC_UC4_65_difference_of_5_00_is_not_to_review() {
        CashierSession shortage = newSession();
        shortage.recordClosingCash(Money.ofCents(9_500));
        CashierSession surplus = newSession();
        surplus.recordClosingCash(Money.ofCents(10_500));

        assertFalse(shortage.close(END));
        assertFalse(surplus.close(END));
        assertFalse(shortage.isToReview());
        assertEquals(END, shortage.getEndTime());
        assertFalse(shortage.isOpen());
    }

    // TC-UC4-66: a difference larger than 5.00 is to review, a shortage and a surplus alike (BR-17, FR-74)
    @Test
    void TC_UC4_66_difference_above_5_00_is_to_review() {
        CashierSession shortage = newSession();
        shortage.recordClosingCash(Money.ofCents(9_499));
        CashierSession surplus = newSession();
        surplus.recordClosingCash(Money.ofCents(10_501));

        assertTrue(shortage.close(END));
        assertTrue(surplus.close(END));
        assertTrue(shortage.isToReview());
        assertTrue(surplus.isToReview());
    }

    // TC-UC4-67: closing without the closing count is refused and the session stays open (Contract 21)
    @Test
    void TC_UC4_67_close_needs_the_closing_cash() {
        CashierSession session = newSession();

        assertThrows(IllegalStateException.class, () -> session.close(END));
        assertTrue(session.isOpen());
        assertFalse(session.isToReview());
    }

    // TC-UC4-68: an interrupted session ends at the restart, is marked interrupted and has no closing cash (FR-63)
    @Test
    void TC_UC4_68_interrupt_sets_end_time_and_flag() {
        CashierSession session = newSession();

        session.interrupt(END);

        assertEquals(END, session.getEndTime());
        assertTrue(session.isInterrupted());
        assertNull(session.getClosingCash());
        assertNull(session.getDifference());
        assertFalse(session.isToReview());
    }

    // TC-UC4-69: the review clears the flag and records who, when and why (Contract 29)
    @Test
    void TC_UC4_69_mark_reviewed_records_the_review() {
        CashierSession session = newSession();
        session.recordClosingCash(Money.ofCents(5_000));
        session.close(END);
        Instant reviewTime = Instant.parse("2026-12-09T08:00:00Z");

        session.markReviewed(MANAGER, "counted again, bag of coins found", reviewTime);

        assertFalse(session.isToReview());
        assertSame(MANAGER, session.getReviewedBy());
        assertEquals("counted again, bag of coins found", session.getReviewReason());
        assertEquals(reviewTime, session.getReviewedAt());
    }

    // TC-UC4-70: a session that is not (or no longer) to review refuses a second review and nothing changes (Contract 29)
    @Test
    void TC_UC4_70_second_review_is_refused() {
        CashierSession session = newSession();
        session.recordClosingCash(Money.ofCents(5_000));
        session.close(END);
        session.markReviewed(MANAGER, "first", END);

        assertThrows(IllegalStateException.class, () -> session.markReviewed(MANAGER, "second", END));
        assertEquals("first", session.getReviewReason());
    }

    // TC-UC4-71: a session that was never to review cannot be reviewed
    @Test
    void TC_UC4_71_session_without_flag_cannot_be_reviewed() {
        CashierSession session = newSession();
        session.recordClosingCash(Money.ofCents(10_000));
        session.close(END);

        assertThrows(IllegalStateException.class, () -> session.markReviewed(MANAGER, "reason", END));
        assertNull(session.getReviewedBy());
    }
}
