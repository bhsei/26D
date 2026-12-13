package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.application.interfaces.DrawerReason;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.shared.Money;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests of CashPaymentMethod.refund (UC2 9a, FR-25, IR-14). The drawer is a fake. */
class CashRefundTest {

    // TC-UC2-35: a cash refund opens the drawer for the employee, with the reason CASH_REFUND, and is paid
    @Test
    void cashRefundOpensTheDrawer() {
        List<String> openings = new ArrayList<>();
        CashDrawer drawer = (reason, employeeID) -> {
            openings.add(reason + ":" + employeeID);
            return DrawerStatus.OPENED;
        };
        CashPaymentMethod cash = new CashPaymentMethod(drawer, () -> "E-017", Clock.systemUTC());

        RefundOutcome outcome = cash.refund("R01-000009", null, Money.ofCents(2750), "E-017");

        assertEquals(RefundState.CASH_PAID, outcome.state());
        assertTrue(outcome.drawerOpened());
        assertEquals(List.of(DrawerReason.CASH_REFUND + ":E-017"), openings);
    }

    // IR-14: a drawer that does not open does not stop the refund: the cashier opens it with the key
    @Test
    void drawerErrorDoesNotStopTheRefund() {
        CashDrawer drawer = (reason, employeeID) -> DrawerStatus.ERROR;
        CashPaymentMethod cash = new CashPaymentMethod(drawer, () -> "E-017", Clock.systemUTC());

        RefundOutcome outcome = cash.refund("R01-000009", null, Money.ofCents(100), "E-017");

        assertEquals(RefundState.CASH_PAID, outcome.state());
        assertEquals(Boolean.FALSE, outcome.drawerOpened());
    }
}
