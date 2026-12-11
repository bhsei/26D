package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.RefundData;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests of RentalReturn and of the UC5 methods of Rental and Item (contracts 22 to 28, and 4 for 7b). */
class RentalReturnTest {

    static final LocalDate RENTED = LocalDate.of(2026, 12, 1);
    static final LocalDate DUE = LocalDate.of(2026, 12, 4);

    /** A rentable product: 5.00 per day, deposit 50.00. */
    static ProductDescription drill() {
        return new ProductDescription("P-2001", "Drill", Money.ofCents(9900), 2, 1, true, Money.ofCents(500),
                Money.ofCents(5000));
    }

    /** A rental of 3 days of the given items (due 4 Dec), paid in cash, with the items rented. */
    static Rental paidRental(Item... items) {
        Rental rental = new Rental("R01-000010", RENTED);
        rental.setCustomer(new Customer("C-000001"));
        for (Item item : items) {
            rental.addLine(item);
            rental.setPeriod(rental.lines().size(), 3);
        }
        rental.applyDefaultTaxRate(BigDecimal.ZERO);
        rental.complete();
        rental.setPayment(new CashPayment(rental.getTotal(), Instant.parse("2026-12-01T09:00:00Z"), rental.getTotal()));
        rental.setItemsRented();
        return rental;
    }

    static Item item(String serial) {
        return new Item(serial, ItemStatus.AVAILABLE, drill());
    }

    static RentalReturn returnOf(Rental rental, RentalLineItem line) {
        RentalReturn rr = new RentalReturn("R01-000020", Instant.parse("2026-12-06T10:00:00Z"));
        rr.setRentalLine(rental, line);
        return rr;
    }

    // TC-UC5-01: a new rental return is not complete (Contract 22)
    @Test
    void newRentalReturn() {
        RentalReturn rr = new RentalReturn("R01-000020", Instant.parse("2026-12-06T10:00:00Z"));
        assertFalse(rr.isComplete());
        assertEquals("RENTAL_RETURN", rr.transactionType());
    }

    // TC-UC5-02: the rental line found shows customer, item, dates, deposit and tender (Contract 23)
    @Test
    void rentalLineData() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn rr = new RentalReturn("R01-000020", Instant.parse("2026-12-06T10:00:00Z"));
        RentalLineData data = rr.setRentalLine(rental, rental.lines().get(0));
        assertEquals(new RentalLineData("R01-000010", "C-000001", "KY-0001", "Drill", RENTED, DUE,
                Money.ofCents(5000), TenderType.CASH), data);
        assertThrows(IllegalStateException.class, () -> rr.setRentalLine(rental, rental.lines().get(0)));
    }

    // TC-UC5-03: the open line of a rental by serial number or receipt number; SEVERAL and NONE (5a)
    @Test
    void openLineOfARental() {
        Rental rental = paidRental(item("KY-0001"), item("KY-0002"));
        assertEquals(OpenLineResult.Kind.SEVERAL, rental.openLineFor("R01-000010").kind());
        OpenLineResult second = rental.openLineFor("KY-0002");
        assertEquals(OpenLineResult.Kind.LINE, second.kind());
        assertSame(rental.lines().get(1), second.line());
        rental.lines().get(0).close();
        assertEquals(OpenLineResult.Kind.NONE, rental.openLineFor("KY-0001").kind());
        assertEquals(OpenLineResult.Kind.LINE, rental.openLineFor("R01-000010").kind());
        assertEquals(OpenLineResult.Kind.NONE, rental.openLineFor("KY-9999").kind());
    }

    // TC-UC5-04: returned on time: no late fee, the whole deposit is refunded (Contract 26, BR-10)
    @Test
    void onTime() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn rr = returnOf(rental, rental.lines().get(0));
        assertEquals(Money.ZERO, rr.recordCondition(ItemCondition.UNDAMAGED, null, DUE));
        assertEquals(0, rr.getDaysLate());
        RefundData refund = rr.calculateRefund();
        assertEquals(Money.ofCents(5000), refund.refundTotal());
        assertEquals(Money.ZERO, refund.amountDue());
        assertEquals(Money.ZERO, refund.amountKept());
    }

    // TC-UC5-05: 2 days late: late fee 2 x 5.00 and its tax are kept from the deposit (BR-16, BR-10)
    @Test
    void late() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn rr = returnOf(rental, rental.lines().get(0));
        assertEquals(Money.ofCents(1000), rr.recordCondition(ItemCondition.UNDAMAGED, null, DUE.plusDays(2)));
        assertEquals(2, rr.getDaysLate());
        TaxRequest request = rr.toTaxRequest();
        assertEquals(TaxRequest.Type.RENTAL_RETURN, request.type());
        assertEquals(new TaxRequest.Line("P-2001", 2, Money.ofCents(1000)), request.lines().get(0));
        rr.setLateFeeTax(Money.ofCents(100), false);
        RefundData refund = rr.calculateRefund();
        assertEquals(Money.ofCents(3900), refund.refundTotal());
        assertEquals(Money.ofCents(1100), refund.amountKept());
        assertFalse(rr.isTaxToBeCorrected());
    }

    // TC-UC5-06: late fee and tax above the deposit: no refund, the difference is still due (7b); default rate (7a1)
    @Test
    void lateFeeAboveTheDeposit() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn rr = returnOf(rental, rental.lines().get(0));
        rr.recordCondition(ItemCondition.UNDAMAGED, null, DUE.plusDays(15));
        rr.applyDefaultTaxRate(new BigDecimal("0.10"));
        RefundData refund = rr.calculateRefund();
        // 15 x 5.00 = 75.00, tax 7.50, deposit 50.00
        assertEquals(Money.ZERO, refund.refundTotal());
        assertEquals(Money.ofCents(3250), refund.amountDue());
        assertEquals(Money.ofCents(5000), refund.amountKept());
        assertTrue(rr.isTaxToBeCorrected());
        assertThrows(IllegalStateException.class, rr::complete);
    }

    // TC-UC5-07: a damaged item needs a note; the store manager confirms it and the whole deposit is kept (6a)
    @Test
    void damaged() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn rr = returnOf(rental, rental.lines().get(0));
        assertThrows(IllegalArgumentException.class, () -> rr.recordCondition(ItemCondition.DAMAGED, " ", DUE));
        assertThrows(IllegalArgumentException.class, () -> rr.recordCondition(ItemCondition.RESELLABLE, null, DUE));
        rr.recordCondition(ItemCondition.DAMAGED, "broken chuck", DUE.plusDays(1));
        assertThrows(IllegalStateException.class, rr::calculateRefund);
        assertThrows(IllegalStateException.class, rr::refundTotal);
        Employee manager = new Employee("M1", "Maria", EmployeeRole.STORE_MANAGER, true);
        rr.confirmDamage(manager);
        assertEquals(Money.ZERO, rr.refundTotal());
        assertEquals(Money.ofCents(5000), rr.getAmountKept());
        assertEquals(Money.ZERO, rr.amountDue());
        assertSame(manager, rr.getConfirmedBy());
        AccountingRecord record = rr.complete();
        assertEquals(ItemStatus.UNDER_MAINTENANCE, rental.lines().get(0).item().status());
        assertEquals("RENTAL_RETURN", record.getType());
    }

    // TC-UC5-08: completion: the line and the rental are closed, the item is available, the cash refund is counted
    @Test
    void completeWithCashRefund() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn rr = returnOf(rental, rental.lines().get(0));
        rr.recordCondition(ItemCondition.UNDAMAGED, null, DUE);
        rr.calculateRefund();
        assertEquals(TenderType.CASH, rr.rentalPayment().tender());
        rr.addRefund(RefundOutcome.cashPaid(true));
        AccountingRecord record = rr.complete();
        assertTrue(rr.isComplete());
        assertTrue(rental.lines().get(0).isClosed());
        assertTrue(rental.isClosed());
        assertFalse(rental.isRefundPending());
        assertEquals(ItemStatus.AVAILABLE, rental.lines().get(0).item().status());
        assertEquals(RefundState.CASH_PAID, rr.getRefund().getState());
        assertEquals(Money.ofCents(5000), rr.cashRefunded());
        assertEquals(Money.ZERO, record.getTotal());
        // receipt: the deposit and the deposit refunded (no late fee)
        assertEquals(2, rr.getReceipt().getLines().size());
    }

    // TC-UC5-09: a rental with another item still out stays open; a PENDING card refund closes it as refund pending
    @Test
    void rentalWithTwoItems() {
        Rental rental = paidRental(item("KY-0001"), item("KY-0002"));
        RentalReturn first = returnOf(rental, rental.lines().get(0));
        first.recordCondition(ItemCondition.UNDAMAGED, null, DUE);
        first.calculateRefund();
        first.addRefund(RefundOutcome.cashPaid(true));
        first.complete();
        assertFalse(rental.isClosed());
        assertTrue(rental.hasOpenLine());

        RentalReturn second = returnOf(rental, rental.lines().get(1));
        second.recordCondition(ItemCondition.UNDAMAGED, null, DUE);
        second.calculateRefund();
        second.addRefund(RefundOutcome.pending());
        second.complete();
        assertTrue(rental.isClosed());
        assertTrue(rental.isRefundPending());
        assertEquals(Money.ZERO, second.cashRefunded());
    }

    // Avni (W13): the parts of RentalReturn that the repository needs

    static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    @Test
    void newRentalReturnHasItsIDAndDateAndIsNotComplete() {
        RentalReturn r = new RentalReturn("R01-000050", NOW);
        assertEquals("R01-000050", r.transactionID());
        assertEquals(NOW, r.getDateTime());
        assertEquals(Money.ZERO, r.getSubtotal());
        assertFalse(r.isComplete());
        assertNull(r.getRentalLine());
        assertNull(r.getConfirmedBy());
        assertNull(r.getRefund());
        assertEquals("RENTAL_RETURN", r.transactionType());
    }

    @Test
    void settingTheRentalLineGivesTheRentalDataAndTheLineNumberForTheRepository() {
        Rental rental = new Rental("R01-000001", NOW);
        rental.addLine(RentalLineItemTest.drill("S1"));
        RentalLineItem second = rental.addLine(RentalLineItemTest.drill("S2"));
        RentalReturn r = new RentalReturn("R01-000050", NOW);
        RentalData data = r.setRentalLine(second);
        assertEquals("Drill", data.name());
        assertEquals(Money.ofCents(500), data.feePerDay());
        assertEquals("R01-000001", r.getRentalLine().rentalTransactionID());
        assertEquals(2, r.getRentalLine().lineNumber());
    }

    @Test
    void confirmDamageKeepsTheManager() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn r = returnOf(rental, rental.lines().get(0));
        r.recordCondition(ItemCondition.DAMAGED, "broken chuck", DUE);
        Employee manager = new Employee("M1", "Maria", EmployeeRole.STORE_MANAGER, true);
        r.confirmDamage(manager);
        assertEquals(manager, r.getConfirmedBy());
    }

    @Test
    void sessionCreatesTheRentalReturnAndKeepsIt() {
        CashierSession session = new CashierSession("S1", new Employee("C7", "Carlos", EmployeeRole.CASHIER, true),
                NOW, Money.ofCents(10000));
        RentalReturn r = session.createRentalReturn("R01-000051");
        assertEquals("R01-000051", r.transactionID());
        assertTrue(session.hasOpenTransaction());
    }

    // TC-UC5-20: 5b the open rentals of the customer; only an open one of that list can be selected (contracts 24, 25)
    @Test
    void openRentalsOfCustomer() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn rr = new RentalReturn("R01-000020", Instant.parse("2026-12-06T10:00:00Z"));
        assertTrue(rr.openRentalOfCustomer("R01-000010").isEmpty());
        rr.setCustomer(new Customer("C-000001"), List.of(rental));
        assertEquals("C-000001", rr.customer().getCustomerID());
        assertSame(rental, rr.openRentalOfCustomer("R01-000010").orElseThrow());
        assertTrue(rr.openRentalOfCustomer("R01-000011").isEmpty());
        rr.setRentalLine(rental, rental.lines().get(0));
        assertThrows(IllegalStateException.class, () -> rr.setCustomer(new Customer("C-000001"), List.of(rental)));
    }

    // TC-UC5-21: 7b the amount still due is paid before the rental return is complete, exactly for a card or check
    @Test
    void payTheAmountDue() {
        Rental rental = paidRental(item("KY-0001"));
        RentalReturn rr = returnOf(rental, rental.lines().get(0));
        rr.recordCondition(ItemCondition.UNDAMAGED, null, DUE.plusDays(12));      // 60.00 late fee, no tax
        assertEquals(PayCheck.NOT_COMPLETE, rr.canBePaid(Money.ofCents(1000), TenderType.CASH));
        rr.setLateFeeTax(Money.ZERO, false);
        rr.calculateRefund();
        assertEquals(Money.ofCents(1000), rr.amountDue());
        assertEquals(PayCheck.WRONG_AMOUNT, rr.canBePaid(Money.ofCents(1500), TenderType.CHECK));
        assertEquals(PayCheck.OK, rr.canBePaid(Money.ofCents(1000), TenderType.CREDIT_CARD));
        assertEquals(PayCheck.OK, rr.canBePaid(Money.ofCents(2000), TenderType.CASH));
        rr.setPayment(new CashPayment(rr.amountDue(), Instant.parse("2026-12-16T10:00:00Z"), Money.ofCents(2000)));
        assertEquals(PayCheck.ALREADY_PAID, rr.canBePaid(Money.ofCents(1000), TenderType.CASH));
    }
}
