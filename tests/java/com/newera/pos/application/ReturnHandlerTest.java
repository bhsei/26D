package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.Return;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

/** Unit tests of ReturnHandler (UC2): makeNewReturn (Contract 5) and cancelReturn (Contract 36). */
class ReturnHandlerTest {

    /** An open session: the constructor for fakes leaves the end time empty. */
    static class OpenSession extends CashierSession {
    }

    /** A TransactionRepository that only gives the next transaction ID; any other call is an error of the test. */
    static TransactionRepository repository() {
        return (TransactionRepository) Proxy.newProxyInstance(TransactionRepository.class.getClassLoader(),
                new Class<?>[] {TransactionRepository.class}, (proxy, method, args) -> {
                    if (method.getName().equals("nextTransactionID")) {
                        return "R01-000007";
                    }
                    throw new AssertionError("unexpected call: " + method.getName());
                });
    }

    // TC-UC2-11: a new return gets the next transaction ID and belongs to the session, not complete, FR-20
    @Test
    void makeNewReturnCreatesAReturnOfTheSession() {
        CashierSession session = new OpenSession();
        ReturnHandler handler = new ReturnHandler(session, repository());

        String id = handler.makeNewReturn();

        assertEquals("R01-000007", id);
        assertEquals(1, session.getTransactions().size());
        Return r = (Return) session.getTransactions().get(0);
        assertEquals("R01-000007", r.transactionID());
        assertFalse(r.isComplete());
    }

    // TC-UC2-12: cancelling a return that is not confirmed removes it from the session, FR-24, Contract 36
    @Test
    void cancelReturnRemovesTheReturnFromTheSession() {
        CashierSession session = new OpenSession();
        ReturnHandler handler = new ReturnHandler(session, repository());
        handler.makeNewReturn();

        handler.cancelReturn();

        assertTrue(session.getTransactions().isEmpty());
    }

    // TC-UC2-13: there is nothing to cancel when no return is active
    @Test
    void cancelWithoutAReturnIsRefused() {
        ReturnHandler handler = new ReturnHandler(new OpenSession(), repository());
        assertThrows(IllegalStateException.class, handler::cancelReturn);
    }

    @Test
    void secondCancelIsRefused() {
        ReturnHandler handler = new ReturnHandler(new OpenSession(), repository());
        handler.makeNewReturn();
        handler.cancelReturn();
        assertThrows(IllegalStateException.class, handler::cancelReturn);
    }
}
