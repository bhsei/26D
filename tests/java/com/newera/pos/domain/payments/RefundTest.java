package com.newera.pos.domain.payments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.shared.Money;
import org.junit.jupiter.api.Test;

/** Unit tests of Refund and RefundOutcome (UC2, FR-25, FR-26). */
class RefundTest {

    // TC-UC2-32: a refund keeps its amount, tender, state and reference
    @Test
    void refundKeepsItsData() {
        Refund r = new Refund(TenderType.CREDIT_CARD, Money.ofCents(2750), RefundState.PENDING, null);
        assertEquals(Money.ofCents(2750), r.getAmount());
        assertEquals(TenderType.CREDIT_CARD, r.getTender());
        assertEquals(RefundState.PENDING, r.getState());
        assertNull(r.getReference());
    }

    // TC-UC2-33: the state of a pending card refund changes when the Payment Service answers, FR-77
    @Test
    void stateChangesWithTheReference() {
        Refund r = new Refund(TenderType.CREDIT_CARD, Money.ofCents(2750), RefundState.PENDING, null);
        r.setState(RefundState.CARD_REFUNDED, "REF-1");
        assertEquals(RefundState.CARD_REFUNDED, r.getState());
        assertEquals("REF-1", r.getReference());
    }

    @Test
    void tenderAmountAndStateAreRequired() {
        assertThrows(NullPointerException.class,
                () -> new Refund(null, Money.ZERO, RefundState.PENDING, null));
        assertThrows(NullPointerException.class,
                () -> new Refund(TenderType.CASH, null, RefundState.PENDING, null));
        assertThrows(NullPointerException.class,
                () -> new Refund(TenderType.CASH, Money.ZERO, null, null));
    }

    // TC-UC2-34: only a failed card refund or a check needs a manager; the other outcomes can be saved, FR-25
    @Test
    void outcomesThatCanBeSaved() {
        assertTrue(RefundOutcome.cashPaid(true).canBeSaved());
        assertTrue(RefundOutcome.cardRefunded("REF-1").canBeSaved());
        assertTrue(RefundOutcome.pending().canBeSaved());
        assertFalse(RefundOutcome.needsApproval("DECLINED").canBeSaved());
    }

    @Test
    void outcomeData() {
        assertEquals(RefundState.CASH_PAID, RefundOutcome.cashPaid(false).state());
        assertEquals(Boolean.FALSE, RefundOutcome.cashPaid(false).drawerOpened());
        assertEquals("REF-1", RefundOutcome.cardRefunded("REF-1").reference());
        assertEquals("DECLINED", RefundOutcome.needsApproval("DECLINED").reason());
        assertNull(RefundOutcome.pending().drawerOpened());
    }
}
