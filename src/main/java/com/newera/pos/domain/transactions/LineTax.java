package com.newera.pos.domain.transactions;

import com.newera.pos.domain.shared.Money;

/**
 * LineTax: the tax of one line, as answered by the Tax Calculator (system_interfaces.md §4.1).
 * The line number is the position of the line in the {@link TaxRequest}, starting at 1, as {@code line_no}
 * in the data model: the item ID is not enough, because the same item can be on two lines of a transaction.
 * The list is passed to {@code setTax(taxPerLine)} of the transaction, which stores the tax per line (data model §6).
 */
public record LineTax(int lineNumber, Money tax) { }
