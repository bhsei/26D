package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests of Sale and SaleLineItem (UC1, contracts 1 to 4, 31 and 32). */
class SaleTest {

    static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    static ProductDescription hammer() {
        return new ProductDescription("P-HAMMER", "Hammer", Money.ofCents(1250), 5, 2, false, null, null);
    }

    static ProductDescription nails() {
        return new ProductDescription("P-NAILS", "Box of nails", Money.ofCents(399), 1, 10, false, null, null);
    }

    static Sale saleWithTwoLines() {
        Sale sale = new Sale("R01-000001", NOW);
        sale.addLineItem(hammer(), 2);
        sale.addLineItem(nails(), 3);
        return sale;
    }

    // TC-UC1-01: a new sale is not complete and has a subtotal of 0 (Contract 1)
    @Test
    void newSale() {
        Sale sale = new Sale("R01-000001", NOW);
        assertEquals("R01-000001", sale.transactionID());
        assertEquals(Money.ZERO, sale.getSubtotal());
        assertFalse(sale.isComplete());
        assertFalse(sale.hasLines());
        assertEquals("SALE", sale.transactionType());
    }

    // TC-UC1-02: each line has the price of the product and the running subtotal is updated (Contract 2)
    @Test
    void linesAndRunningSubtotal() {
        Sale sale = saleWithTwoLines();
        assertEquals(2, sale.lines().size());
        assertEquals(1, sale.lines().get(0).getLineNumber());
        assertEquals(Money.ofCents(2500), sale.lines().get(0).getSubtotal());
        assertEquals(Money.ofCents(2500 + 1197), sale.getSubtotal());
    }

    @Test
    void quantityMustBePositive() {
        Sale sale = new Sale("R01-000001", NOW);
        assertThrows(IllegalArgumentException.class, () -> sale.addLineItem(hammer(), 0));
    }

    // TC-UC1-03: a removed line is gone, the subtotal is updated and the numbers of the other lines stay (Contract 32)
    @Test
    void removeLine() {
        Sale sale = saleWithTwoLines();
        assertEquals(Money.ofCents(1197), sale.removeLineItem(1));
        assertEquals(1, sale.lines().size());
        assertEquals(2, sale.lines().get(0).getLineNumber());
        SaleLineItem next = sale.addLineItem(hammer(), 1);
        assertEquals(3, next.getLineNumber());
        assertThrows(IllegalArgumentException.class, () -> sale.removeLineItem(1));
    }

    // TC-UC1-04: a price approved by a store manager changes the line, not the product (Contract 31)
    @Test
    void overridePrice() {
        Sale sale = saleWithTwoLines();
        Employee manager = new Employee("M1", "Maria", EmployeeRole.STORE_MANAGER, true);
        SaleLineItem line = sale.overridePrice(1, Money.ofCents(1000), manager);
        assertEquals(Money.ofCents(2000), line.getSubtotal());
        assertSame(manager, line.getPriceApprovedBy());
        assertEquals(Money.ofCents(1250), line.getProduct().getPrice());
        assertEquals(Money.ofCents(2000 + 1197), sale.getSubtotal());
        assertThrows(IllegalArgumentException.class, () -> sale.overridePrice(1, Money.ofCents(-1), manager));
    }

    // TC-UC1-05: the tax request has one line per sale line, in order (dsd_uc1_endSale)
    @Test
    void taxRequest() {
        TaxRequest request = saleWithTwoLines().toTaxRequest();
        assertEquals("R01-000001", request.transactionID());
        assertEquals(TaxRequest.Type.SALE, request.type());
        assertEquals(LocalDate.of(2026, 12, 8), request.date());
        assertEquals(new TaxRequest.Line("P-NAILS", 3, Money.ofCents(1197)), request.lines().get(1));
    }

    // TC-UC1-06: tax of the Tax Calculator, then total = subtotal + tax (Contract 3)
    @Test
    void taxFromTheCalculatorAndTotal() {
        Sale sale = saleWithTwoLines();
        sale.setTax(List.of(new LineTax(1, Money.ofCents(200)), new LineTax(2, Money.ofCents(96))));
        TotalData totals = sale.complete();
        assertEquals(Money.ofCents(296), totals.tax());
        assertEquals(Money.ofCents(3697 + 296), totals.total());
        assertFalse(totals.taxToBeCorrected());
        assertTrue(sale.isComplete());
    }

    // The line number of a LineTax is the position in the tax request, also after a removal
    @Test
    void taxAfterARemovedLine() {
        Sale sale = saleWithTwoLines();
        sale.removeLineItem(1);
        sale.setTax(List.of(new LineTax(1, Money.ofCents(96))));
        assertEquals(Money.ofCents(96), sale.lines().get(0).getTax());
    }

    // TC-UC1-07: 7a, default tax rate per line, rounded half up, and the mark "tax to be corrected" (IR-05)
    @Test
    void defaultTaxRate() {
        Sale sale = saleWithTwoLines();
        sale.applyDefaultTaxRate(new BigDecimal("0.07"));
        // 25.00 x 7% = 1.75; 11.97 x 7% = 0.8379 -> 0.84
        TotalData totals = sale.complete();
        assertEquals(Money.ofCents(175 + 84), totals.tax());
        assertTrue(totals.taxToBeCorrected());
        assertTrue(sale.createAccountingRecord().isTaxToBeCorrected());
    }

    @Test
    void noChangeAfterTheEnd() {
        Sale sale = saleWithTwoLines();
        sale.applyDefaultTaxRate(new BigDecimal("0.07"));
        sale.complete();
        assertThrows(IllegalStateException.class, () -> sale.addLineItem(hammer(), 1));
        assertThrows(IllegalStateException.class, () -> sale.removeLineItem(1));
    }

    @Test
    void endNeedsLines() {
        assertThrows(IllegalStateException.class, () -> new Sale("R01-000001", NOW).complete());
    }

    // TC-UC1-08: preconditions of the payment: complete, not paid, cash >= total, card and check = total (Contract 4)
    @Test
    void canBePaid() {
        Sale sale = saleWithTwoLines();
        assertEquals(PayCheck.NOT_COMPLETE, sale.canBePaid(Money.ofCents(10000), TenderType.CASH));
        sale.setTax(List.of(new LineTax(1, Money.ofCents(200)), new LineTax(2, Money.ofCents(96))));
        sale.complete();
        Money total = Money.ofCents(3993);
        assertEquals(PayCheck.OK, sale.canBePaid(Money.ofCents(5000), TenderType.CASH));
        assertEquals(PayCheck.OK, sale.canBePaid(total, TenderType.CASH));
        assertEquals(PayCheck.WRONG_AMOUNT, sale.canBePaid(Money.ofCents(3992), TenderType.CASH));
        assertEquals(PayCheck.OK, sale.canBePaid(total, TenderType.CREDIT_CARD));
        assertEquals(PayCheck.WRONG_AMOUNT, sale.canBePaid(Money.ofCents(5000), TenderType.CREDIT_CARD));
        assertEquals(PayCheck.WRONG_AMOUNT, sale.canBePaid(Money.ofCents(5000), TenderType.CHECK));
        sale.setPayment(new CashPayment(total, NOW, Money.ofCents(5000)));
        assertEquals(PayCheck.ALREADY_PAID, sale.canBePaid(total, TenderType.CASH));
    }

    // TC-UC1-09: after the payment the sale is paid, the stock goes down (also below zero, FR-19) and the receipt and
    // the Accounting record have the data of the sale (FR-14, FR-71, IR-06)
    @Test
    void paidSale() {
        Sale sale = saleWithTwoLines();
        sale.setTax(List.of(new LineTax(1, Money.ofCents(200)), new LineTax(2, Money.ofCents(96))));
        sale.complete();
        Money total = Money.ofCents(3993);
        sale.setPayment(new CashPayment(total, NOW, Money.ofCents(5000)));
        assertTrue(sale.isPaid());
        assertThrows(IllegalStateException.class,
                () -> sale.setPayment(new CashPayment(total, NOW, Money.ofCents(5000))));
        sale.reduceStock();
        assertEquals(3, sale.lines().get(0).getProduct().getStockLevel());
        assertEquals(-2, sale.lines().get(1).getProduct().getStockLevel());
        assertTrue(sale.lines().get(1).getProduct().needsReorder());

        Receipt receipt = sale.getReceipt();
        assertEquals("R01-000001", receipt.getNumber());
        assertEquals(2, receipt.getLines().size());
        assertEquals(new Receipt.Line("Hammer", 2, Money.ofCents(1250), Money.ofCents(2500)), receipt.getLines().get(0));
        assertEquals(Money.ofCents(1007), receipt.getChangeDue());
        assertNull(receipt.getLast4());

        AccountingRecord record = sale.createAccountingRecord();
        assertEquals("R01-000001", record.getTransactionID());
        assertEquals("SALE", record.getType());
        assertEquals(total, record.getTotal());
        assertEquals(TenderType.CASH, record.getTender());
        assertEquals(RecordStatus.WAITING, record.getStatus());
        assertEquals(total, sale.cashReceived());
        assertEquals(Money.ZERO, sale.cashRefunded());
    }

    @Test
    void cardReceiptShowsOnlyTheLastFourDigits() {
        Sale sale = saleWithTwoLines();
        sale.applyDefaultTaxRate(BigDecimal.ZERO);
        sale.complete();
        sale.setPayment(new CreditCardPayment(sale.getTotal(), NOW, "4242", "A1", "REF-1"));
        assertEquals("4242", sale.getReceipt().getLast4());
        assertEquals("A1", sale.getReceipt().getAuthorizationCode());
        assertEquals(Money.ZERO, sale.cashReceived());
    }

    // UC2: the value of returned units is the price and tax paid in the sale (FR-23)
    @Test
    void refundValueOfALine() {
        Sale sale = saleWithTwoLines();
        sale.setTax(List.of(new LineTax(1, Money.ofCents(200)), new LineTax(2, Money.ofCents(96))));
        SaleLineItem nailsLine = sale.findLine("P-NAILS");
        // 3 boxes: 11.97 + 0.96 = 12.93; 1 box = 4.31
        assertEquals(Money.ofCents(431), nailsLine.refundValue(1));
        assertEquals(Money.ofCents(1293), nailsLine.refundValue(3));
        assertNull(sale.findLine("P-UNKNOWN"));
    }
}
