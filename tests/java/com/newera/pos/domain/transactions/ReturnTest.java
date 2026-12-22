package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit tests of Return (UC2, contracts 5, 6, 7 and 37) on a real Sale: 3 notebooks at 10.00 and 2 pens at 5.00,
 * with a tax of 10 %, so a notebook is refunded 11.00 and a pen 5.50.
 */
class ReturnTest {

    private static Sale sale() {
        Sale sale = new Sale("R01-000042", Instant.parse("2026-12-01T02:00:00Z"));
        sale.addLineItem(new ProductDescription("1001", "Notebook", Money.ofCents(1000), 25, 5, false, Money.ZERO,
                Money.ZERO), 3);
        sale.addLineItem(new ProductDescription("1002", "Pen", Money.ofCents(500), 40, 5, false, Money.ZERO,
                Money.ZERO), 2);
        sale.applyDefaultTaxRate(new BigDecimal("0.10"));
        return sale;
    }

    private static Return returnOf(Sale sale, Map<Integer, Integer> alreadyReturned) {
        Return r = new Return("R01-000050");
        r.setSale(sale, alreadyReturned);
        return r;
    }

    // TC-UC2-16: a new return is not complete and has the ID of the transaction, Contract 5
    @Test
    void newReturnIsNotComplete() {
        Return r = new Return("R01-000050");
        assertEquals("R01-000050", r.transactionID());
        assertTrue(!r.isComplete());
        assertEquals(Money.ZERO, r.refundTotal());
    }

    // TC-UC2-17: a line is refunded at the price and tax of the sale, and the refund total is the sum, FR-22, FR-23
    @Test
    void refundIsThePriceAndTaxOfTheSale() {
        Return r = returnOf(sale(), Map.of());
        ReturnLineItem notebooks = r.addLineItem("1001", 2, ItemCondition.RESELLABLE);
        assertEquals(1, notebooks.getLineNumber());
        assertEquals(Money.ofCents(2200), notebooks.refundValue());
        assertEquals(Money.ofCents(2200), r.refundTotal());
        ReturnLineItem pen = r.addLineItem("1002", 1, ItemCondition.NOT_RESELLABLE);
        assertEquals(2, pen.getLineNumber());
        assertEquals(Money.ofCents(550), pen.refundValue());
        assertEquals(Money.ofCents(2750), r.refundTotal());
    }

    // TC-UC2-53: FR-29: the receipt of a return shows the receipt number of the original sale; the receipt of a sale has none
    @Test
    void receiptShowsTheOriginalSale() {
        Sale sale = sale();
        Return r = returnOf(sale, Map.of());
        r.addLineItem("1001", 1, ItemCondition.RESELLABLE);
        assertEquals(sale.getReceiptNumber(), r.getReceipt().getOriginalReceiptNumber());
        assertEquals("R01-000050", r.getReceipt().getNumber());
        assertNull(sale.getReceipt().getOriginalReceiptNumber());
        assertNull(new Return("R01-000051").getReceipt().getOriginalReceiptNumber());
    }

    // TC-UC2-18: an item that is not in the sale is refused, ext. 6a
    @Test
    void itemNotInTheSaleIsRefused() {
        Return r = returnOf(sale(), Map.of());
        Return.LineRejected e = assertThrows(Return.LineRejected.class,
                () -> r.addLineItem("9999", 1, ItemCondition.RESELLABLE));
        assertEquals(Return.Reason.NOT_IN_SALE, e.reason());
        assertTrue(r.lines().isEmpty());
    }

    // TC-UC2-19: the quantity cannot be larger than bought minus returned minus already entered, ext. 6a, FR-22
    @Test
    void quantityIsLimitedByWhatIsLeft() {
        Return r = returnOf(sale(), Map.of(1, 1));
        Return.LineRejected tooMany = assertThrows(Return.LineRejected.class,
                () -> r.addLineItem("1001", 3, ItemCondition.RESELLABLE));
        assertEquals(Return.Reason.QUANTITY_TOO_LARGE, tooMany.reason());
        assertEquals(2, tooMany.quantityLeft());
        r.addLineItem("1001", 1, ItemCondition.RESELLABLE);
        Return.LineRejected again = assertThrows(Return.LineRejected.class,
                () -> r.addLineItem("1001", 2, ItemCondition.RESELLABLE));
        assertEquals(1, again.quantityLeft());
    }

    // TC-UC2-20: a line that was returned in full cannot be returned again (no refund twice)
    @Test
    void nothingIsLeftWhenEverythingWasReturned() {
        Return r = returnOf(sale(), Map.of(2, 2));
        Return.LineRejected e = assertThrows(Return.LineRejected.class,
                () -> r.addLineItem("1002", 1, ItemCondition.RESELLABLE));
        assertEquals(0, e.quantityLeft());
    }

    // TC-UC2-21: removing a line gives the new refund total, FR-22, Contract 37
    @Test
    void removingALineUpdatesTheTotal() {
        Return r = returnOf(sale(), Map.of());
        r.addLineItem("1001", 2, ItemCondition.RESELLABLE);
        r.addLineItem("1002", 1, ItemCondition.RESELLABLE);
        assertEquals(Money.ofCents(550), r.removeLineItem(1));
        assertEquals(Money.ofCents(550), r.refundTotal());
        assertThrows(IllegalArgumentException.class, () -> r.removeLineItem(1));
        // the removed quantity can be entered again
        r.addLineItem("1001", 3, ItemCondition.RESELLABLE);
    }

    @Test
    void sizeAndConditionRules() {
        Return r = returnOf(sale(), Map.of());
        assertThrows(IllegalArgumentException.class, () -> r.addLineItem("1001", 0, ItemCondition.RESELLABLE));
    }

    // TC-UC2-22: no line can be added before the sale is found
    @Test
    void saleIsNeededFirst() {
        Return r = new Return("R01-000050");
        assertThrows(IllegalStateException.class, () -> r.addLineItem("1001", 1, ItemCondition.RESELLABLE));
        assertThrows(IllegalStateException.class, r::originalPayment);
    }

    @Test
    void unpaidSaleHasNoOriginalPayment() {
        assertNull(returnOf(sale(), Map.of()).originalPayment());
    }
}
