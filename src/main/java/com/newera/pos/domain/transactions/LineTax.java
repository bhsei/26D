package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;

/**
 * LineTax: the tax of one line, as answered by the Tax Calculator (system_interfaces.md §4.1).
 * A list of LineTax is in the same order as the lines of the {@link TaxRequest}; it is passed to
 * {@code setTax(taxPerLine)} of the transaction, which stores it per line (data model §6).
 */
public record LineTax(String itemID, Money tax) { }
