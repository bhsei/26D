package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.TaxRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Stub of the Tax Calculator (DC-01, IR-04). It applies one rate to every line, rounded half up per line,
 * and the total is the sum of the lines (data model §6). The default rate 8.25 % is the one of the test data
 * (tests/resources/db). The real Tax Calculator is out of the scope of the project.
 */
public class TaxCalculatorStub extends SimulatedSystem implements TaxCalculator {

    public static final BigDecimal DEFAULT_RATE = new BigDecimal("0.0825");

    private final BigDecimal rate;

    public TaxCalculatorStub() {
        this(DEFAULT_RATE);
    }

    public TaxCalculatorStub(BigDecimal rate) {
        this.rate = rate;
    }

    @Override
    public TaxResult calculateTax(TaxRequest request) {
        simulateNetwork();
        List<LineTax> taxPerLine = new ArrayList<>();
        List<TaxRequest.Line> lines = request.lines();
        for (int i = 0; i < lines.size(); i++) {
            taxPerLine.add(new LineTax(i + 1, lines.get(i).subtotal().times(rate)));
        }
        return TaxResult.ok(taxPerLine);
    }
}
