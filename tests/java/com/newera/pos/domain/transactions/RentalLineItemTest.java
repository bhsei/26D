package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RentalLineItemTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    static Item drill(String serial) {
        ProductDescription p = new ProductDescription("P-DRILL", "Drill", Money.ofCents(9900), 3, 1, true,
                Money.ofCents(500), Money.ofCents(2000));
        return new Item(serial, ItemStatus.AVAILABLE, p);
    }

    // TC-UC3-01: Rental fee = fee per day x days, due date = rental date + days, the deposit of the product
    @Test
    void feeIsFeePerDayTimesDaysAndDueDateIsRentalDatePlusDays() {
        RentalLineItem line = new RentalLineItem(drill("S1"), TODAY);
        LineTerms terms = line.setPeriod(3);
        assertTrue(terms.valid());
        assertEquals(Money.ofCents(1500), terms.rentalFee());
        assertEquals(TODAY.plusDays(3), terms.dueDate());
        assertEquals(Money.ofCents(2000), terms.deposit());
        assertEquals(TODAY.plusDays(3), line.dueDate());
    }

    // TC-UC3-02: Only 1, 3 or 7 days are accepted; 0, 2, 5, 14 and -1 days are refused
    @Test
    void allowedPeriodsAreOneThreeAndSevenDays() {
        for (int days : new int[] {1, 3, 7}) {
            assertTrue(new RentalLineItem(drill("S1"), TODAY).setPeriod(days).valid());
        }
        for (int days : new int[] {0, 2, 5, 14, -1}) {
            assertFalse(new RentalLineItem(drill("S1"), TODAY).setPeriod(days).valid());
        }
    }

    // TC-UC3-03: A refused period keeps the period, fee and due date chosen before
    @Test
    void invalidPeriodChangesNothing() {
        RentalLineItem line = new RentalLineItem(drill("S1"), TODAY);
        line.setPeriod(1);
        assertFalse(line.setPeriod(2).valid());
        assertEquals(1, line.rentalPeriodDays());
        assertEquals(Money.ofCents(500), line.rentalFee());
    }

    // TC-UC3-04: 8a: another period replaces the fee and the due date
    @Test
    void periodCanBeChosenAgain() {
        RentalLineItem line = new RentalLineItem(drill("S1"), TODAY);
        line.setPeriod(1);
        line.setPeriod(7);
        assertEquals(Money.ofCents(3500), line.rentalFee());
        assertEquals(TODAY.plusDays(7), line.dueDate());
    }

    // TC-UC3-05: A line is overdue only when it is open and its due date is before today
    @Test
    void overdueOnlyWhenOpenAndDueDateIsBeforeToday() {
        RentalLineItem line = new RentalLineItem(drill("S1"), TODAY);
        assertFalse(line.isOverdue(TODAY.plusDays(30)));
        line.setPeriod(1);
        assertFalse(line.isOverdue(TODAY.plusDays(1)));
        assertTrue(line.isOverdue(TODAY.plusDays(2)));
        line.close();
        assertTrue(line.isClosed());
        assertFalse(line.isOverdue(TODAY.plusDays(2)));
    }

}
