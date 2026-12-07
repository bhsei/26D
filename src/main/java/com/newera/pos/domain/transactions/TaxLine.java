package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;

/** One line sent to the tax calculator: the product and the rental fee of the line (the deposit is not taxed, BR-10). */
public record TaxLine(String itemID, Money rentalFee) {
}
