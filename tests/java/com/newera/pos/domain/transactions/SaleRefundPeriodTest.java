package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** Unit tests of Sale.isWithinRefundPeriod (UC2, BR-07): a sale can be returned for 30 days. */
class SaleRefundPeriodTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    private static Sale saleOf(LocalDate day) {
        return new Sale("R01-000001", day.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    // TC-UC2-14: a sale of today and a sale of 30 days ago can be returned, BR-07
    @Test
    void saleOfTodayAndOf30DaysAgoAreWithinThePeriod() {
        assertTrue(saleOf(TODAY).isWithinRefundPeriod(TODAY));
        assertTrue(saleOf(TODAY.minusDays(30)).isWithinRefundPeriod(TODAY));
    }

    // TC-UC2-15: a sale of 31 days ago is older than the refund period (ext. 5a), BR-07
    @Test
    void saleOf31DaysAgoIsTooOld() {
        assertFalse(saleOf(TODAY.minusDays(31)).isWithinRefundPeriod(TODAY));
    }
}
