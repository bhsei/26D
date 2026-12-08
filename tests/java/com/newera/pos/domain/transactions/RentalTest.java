package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.shared.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class RentalTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    static Rental rentalWithTwoLines() {
        Rental r = new Rental("T-1", TODAY);
        r.addLine(RentalLineItemTest.drill("S1"));
        r.addLine(RentalLineItemTest.drill("S2"));
        return r;
    }

    @Test
    void addLineAndHasItem() {
        Rental r = new Rental("T-1", TODAY);
        assertFalse(r.hasItem("S1"));
        r.addLine(RentalLineItemTest.drill("S1"));
        assertTrue(r.hasItem("S1"));
        assertFalse(r.hasItem("S2"));
        assertEquals(1, r.lines().size());
    }

    @Test
    void linesKnowTheirRentalAndTheirNumberFromOne() {
        Rental r = rentalWithTwoLines();
        assertEquals("T-1", r.lines().get(0).rentalTransactionID());
        assertEquals(1, r.lines().get(0).lineNumber());
        assertEquals(2, r.lines().get(1).lineNumber());
    }

    @Test
    void setPeriodWorksPerLineNumberStartingAtOne() {
        Rental r = rentalWithTwoLines();
        assertEquals(Money.ofCents(500), r.setPeriod(1, 1).rentalFee());
        assertEquals(Money.ofCents(3500), r.setPeriod(2, 7).rentalFee());
    }

    @Test
    void setPeriodGivesInvalidTermsForWrongLineOrPeriod() {
        Rental r = rentalWithTwoLines();
        assertFalse(r.setPeriod(0, 1).valid());
        assertFalse(r.setPeriod(3, 1).valid());
        assertFalse(r.setPeriod(1, 2).valid());
    }

    @Test
    void customerCanBeSetOrRegistered() {
        Rental r = new Rental("T-1", TODAY);
        Customer c = new Customer("C-1");
        r.setCustomer(c);
        assertEquals(c, r.customer());
        assertEquals(new Customer("C-2"), r.registerNewCustomer("C-2"));
        assertEquals("C-2", r.customer().getCustomerID());
    }

    @Test
    void overdueLineIsFoundOnlyAfterTheDueDate() {
        Rental r = rentalWithTwoLines();
        r.setPeriod(1, 1);
        assertFalse(r.hasOverdueLine(TODAY.plusDays(1)));
        assertTrue(r.hasOverdueLine(TODAY.plusDays(2)));
    }

    @Test
    void taxLinesCarryTheFeeAndNotTheDeposit() {
        Rental r = rentalWithTwoLines();
        r.setPeriod(1, 3);
        r.setPeriod(2, 1);
        List<TaxLine> lines = r.taxLines();
        assertEquals(2, lines.size());
        assertEquals(new TaxLine("P-DRILL", Money.ofCents(1500)), lines.get(0));
        assertEquals(new TaxLine("P-DRILL", Money.ofCents(500)), lines.get(1));
    }

    @Test
    void totalIsFeePlusTaxPlusDeposit() {
        Rental r = rentalWithTwoLines();
        r.setPeriod(1, 3);
        r.setPeriod(2, 1);
        r.setTax(List.of(new LineTax(1, Money.ofCents(150)), new LineTax(2, Money.ofCents(50))));
        RentalTotals t = r.complete();
        assertEquals(Money.ofCents(2000), t.fee());
        assertEquals(Money.ofCents(200), t.tax());
        assertEquals(Money.ofCents(4000), t.deposit());
        assertEquals(Money.ofCents(6200), t.total());
        assertFalse(t.taxToBeCorrected());
        assertTrue(r.isComplete());
        assertEquals(Money.ofCents(6200), r.getTotal());
    }

    @Test
    void defaultTaxRateIsMarkedToBeCorrected() {
        Rental r = rentalWithTwoLines();
        r.setPeriod(1, 3);
        r.setPeriod(2, 1);
        r.applyDefaultTaxRate(new BigDecimal("0.10"));
        RentalTotals t = r.complete();
        assertEquals(Money.ofCents(200), t.tax());
        assertEquals(Money.ofCents(6200), t.total());
        assertTrue(t.taxToBeCorrected());
        assertTrue(r.isTaxToBeCorrected());
    }

    @Test
    void depositIsNotTaxed() {
        Rental r = rentalWithTwoLines();
        r.setPeriod(1, 1);
        r.setPeriod(2, 1);
        r.applyDefaultTaxRate(new BigDecimal("0.10"));
        assertEquals(Money.ofCents(100), r.complete().tax());
    }

    @Test
    void cannotCompleteWithoutLinesOrWithALineWithoutPeriod() {
        assertThrows(IllegalStateException.class, () -> new Rental("T-1", TODAY).complete());
        Rental r = rentalWithTwoLines();
        r.setPeriod(1, 1);
        assertThrows(IllegalStateException.class, r::complete);
    }

    @Test
    void rentalHasItsIDAndDateAsReceiptNumberAndDateTime() {
        Rental r = new Rental("T-1", TODAY);
        assertEquals("T-1", r.transactionID());
        assertEquals("T-1", r.getReceiptNumber());
        assertEquals(TODAY, r.rentalDate());
        assertEquals(Money.ZERO, r.getSubtotal());
        assertFalse(r.isComplete());
        assertFalse(r.isPaid());
    }

    @Test
    void setItemsRentedMarksEveryItemRented() {
        Rental r = rentalWithTwoLines();
        r.setItemsRented();
        for (RentalLineItem l : r.lines()) {
            assertEquals(ItemStatus.RENTED, l.item().status());
        }
    }
}
