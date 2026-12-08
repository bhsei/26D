package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.TaxRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TaxCalculatorStubTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 3);

    @Test
    void calculatesTheTaxPerLineAsInTheTestData() {
        // Sale R1-T0001 of tests/resources/db/test_data_local.sql: 742 + 285 = 1027 cents.
        TaxRequest sale = new TaxRequest("R1-T0001", TaxRequest.Type.SALE, DATE, List.of(
                new TaxRequest.Line("P-1001", 1, Money.ofCents(8999)),
                new TaxRequest.Line("P-1002", 1, Money.ofCents(3450))));

        TaxResult result = new TaxCalculatorStub().calculateTax(sale);

        assertEquals(TaxResult.Status.OK, result.status());
        assertEquals(List.of(new LineTax(1, Money.ofCents(742)), new LineTax(2, Money.ofCents(285))),
                result.taxPerLine());
        assertEquals(Money.ofCents(1027), result.totalTax());
    }

    @Test
    void roundsHalfUpPerLine() {
        // 7500 x 8.25 % = 618.75 -> 619 (rental R1-T0002 of the test data).
        TaxRequest rental = new TaxRequest("R1-T0002", TaxRequest.Type.RENTAL, DATE,
                List.of(new TaxRequest.Line("KY-0001", 1, Money.ofCents(7500))));

        assertEquals(Money.ofCents(619), new TaxCalculatorStub().calculateTax(rental).totalTax());
    }

    @Test
    void numbersTheLinesSoTheSameItemOnTwoLinesKeepsTwoTaxes() {
        TaxRequest sale = new TaxRequest("T1", TaxRequest.Type.SALE, DATE, List.of(
                new TaxRequest.Line("P-1001", 1, Money.ofCents(8999)),
                new TaxRequest.Line("P-1001", 1, Money.ofCents(7999))));

        List<LineTax> taxPerLine = new TaxCalculatorStub().calculateTax(sale).taxPerLine();

        assertEquals(List.of(1, 2), taxPerLine.stream().map(LineTax::lineNumber).toList());
    }

    @Test
    void usesTheRateItIsGiven() {
        TaxRequest request = new TaxRequest("T1", TaxRequest.Type.SALE, DATE,
                List.of(new TaxRequest.Line("P-1", 2, Money.ofCents(1000))));

        assertEquals(Money.ofCents(100), new TaxCalculatorStub(new BigDecimal("0.10")).calculateTax(request).totalTax());
    }
}
