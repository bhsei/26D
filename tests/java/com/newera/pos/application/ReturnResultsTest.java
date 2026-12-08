package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests of the answers of findSale (SaleView) and enterReturnItem (ReturnLineResult). */
class ReturnResultsTest {

    // TC-UC2-07: findSale shows what is left to return on each line, FR-21
    @Test
    void saleViewShowsTheQuantityLeft() {
        SaleView v = SaleView.found("R01-000042", TenderType.CASH,
                List.of(new SaleView.Line(1, "1001", "Notebook", 3, 1), new SaleView.Line(2, "1002", "Pen", 2, 2)));
        assertTrue(v.isFound());
        assertEquals(TenderType.CASH, v.tender());
        assertEquals(2, v.lines().get(0).quantityLeft());
        assertEquals(0, v.lines().get(1).quantityLeft());
    }

    // TC-UC2-08: no sale, too old or not available: no lines and no tender, FR-21, BR-07
    @Test
    void rejectedSaleViewHasNoLines() {
        for (SaleView.Status s : List.of(SaleView.Status.NOT_FOUND, SaleView.Status.TOO_OLD,
                SaleView.Status.SALE_NOT_AVAILABLE)) {
            SaleView v = SaleView.rejected(s);
            assertFalse(v.isFound());
            assertEquals(s, v.status());
            assertTrue(v.lines().isEmpty());
        }
    }

    @Test
    void saleViewKeepsItsOwnCopyOfTheLines() {
        List<SaleView.Line> lines = new ArrayList<>(List.of(new SaleView.Line(1, "1001", "Notebook", 1, 0)));
        SaleView v = SaleView.found("R01-000042", TenderType.CREDIT_CARD, lines);
        lines.clear();
        assertEquals(1, v.lines().size());
        assertThrows(UnsupportedOperationException.class, () -> v.lines().clear());
    }

    // TC-UC2-09: an added line gives the refund value, the refund total and the tender of the sale, FR-22
    @Test
    void addedLine() {
        ReturnLineResult r = ReturnLineResult.added(1, "Notebook", 2, ItemCondition.RESELLABLE,
                Money.ofCents(2200), Money.ofCents(3300), TenderType.CASH);
        assertTrue(r.isOk());
        assertEquals(Money.ofCents(2200), r.refundValue());
        assertEquals(Money.ofCents(3300), r.refundTotal());
    }

    // TC-UC2-10: an item that is not in the sale, or a quantity that is too large, adds no line (ext. 6a)
    @Test
    void rejectedLines() {
        ReturnLineResult none = ReturnLineResult.notInSale();
        assertFalse(none.isOk());
        assertEquals(ReturnLineResult.Status.NOT_IN_SALE, none.status());
        ReturnLineResult big = ReturnLineResult.quantityTooLarge(2);
        assertFalse(big.isOk());
        assertEquals(ReturnLineResult.Status.QUANTITY_TOO_LARGE, big.status());
        assertEquals(2, big.quantityLeft());
    }
}
