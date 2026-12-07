package com.newera.pos.domain.store;

import com.newera.pos.domain.shared.Money;

/**
 * CashCount: the result of the closing count of a cashier session (Contract 20, DSD closeSession):
 * the cash that the system expects in the drawer and the difference with the cash that was counted.
 *
 * @param expected   opening cash + cash received - cash refunded in the session
 * @param difference counted closing cash - expected cash (negative: cash is missing)
 */
public record CashCount(Money expected, Money difference) {
}
