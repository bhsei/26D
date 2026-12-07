package com.newera.pos.application.interfaces;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.LineTax;

import java.util.List;

/**
 * TaxResult: answer of the Tax Calculator (system_interfaces.md §4.1, dsd_uc1_endSale).
 * OK with the tax per line and the total (the sum of the lines, data model §6),
 * or NOT_AVAILABLE after the 5 s timeout; the handler then applies the default tax rate (IR-05).
 */
public record TaxResult(Status status, List<LineTax> taxPerLine, Money totalTax) {

    public enum Status { OK, NOT_AVAILABLE }

    public TaxResult {
        taxPerLine = List.copyOf(taxPerLine);
    }

    public static TaxResult ok(List<LineTax> taxPerLine) {
        Money total = Money.ZERO;
        for (LineTax line : taxPerLine) {
            total = total.plus(line.tax());
        }
        return new TaxResult(Status.OK, taxPerLine, total);
    }

    public static TaxResult notAvailable() {
        return new TaxResult(Status.NOT_AVAILABLE, List.of(), Money.ZERO);
    }

    public boolean isOk() {
        return status == Status.OK;
    }
}
