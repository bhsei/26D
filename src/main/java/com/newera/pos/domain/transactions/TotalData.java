package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;

/**
 * TotalData: answer of {@code Sale.complete()} (dsd_uc1_endSale, Contract 3): subtotal, tax and total, and the mark
 * "tax to be corrected" when the default tax rate was used (IR-05).
 */
public record TotalData(Money subtotal, Money tax, Money total, boolean taxToBeCorrected) { }
