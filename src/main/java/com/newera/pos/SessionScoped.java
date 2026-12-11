package com.newera.pos;

import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Register;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The handler of a use case for the open cashier session of the register (wiring of PosApplication).
 * SaleHandler, ReturnHandler, RentalHandler and RentalReturnHandler are made for one CashierSession, and a session is
 * only opened by enterOpeningCash (Contract 18). So the controllers get their handler from this supplier: a new
 * handler is made when a new session is open, and without an open session the request is refused (409, BR-13).
 */
final class SessionScoped<T> implements Supplier<T> {

    private final Register register;
    private final Function<CashierSession, T> create;
    private CashierSession session;
    private T handler;

    SessionScoped(Register register, Function<CashierSession, T> create) {
        this.register = register;
        this.create = create;
    }

    @Override
    public synchronized T get() {
        CashierSession current = register.currentSession();
        if (current == null) {
            throw new IllegalStateException("there is no open cashier session: log in first");
        }
        if (current != session) {
            session = current;
            handler = create.apply(current);
        }
        return handler;
    }
}
