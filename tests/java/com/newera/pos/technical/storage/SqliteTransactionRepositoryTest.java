package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.RefundRecord;
import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalLineItem;
import com.newera.pos.domain.transactions.Return;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.domain.transactions.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteTransactionRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    private static final Employee MANAGER = new Employee("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true);

    private SqliteDatabase db;
    private SqliteTransactionRepository repo;
    private SqliteItemRepository items;

    @BeforeEach
    void setUp() {
        db = LocalTestDb.withTestData();
        repo = new SqliteTransactionRepository(db, "R01");
        items = new SqliteItemRepository(db);
    }

    /** A completed and paid sale: 2 tents (8999) and 1 stove (3450, overridden to 3000 by the manager). */
    private Sale paidSale(String id, boolean byCard) {
        Sale sale = new Sale(id, NOW);
        sale.addLineItem(items.findProduct("P-1001").orElseThrow(), 2);
        sale.addLineItem(items.findProduct("P-1002").orElseThrow(), 1);
        sale.overridePrice(2, Money.ofCents(3000), MANAGER);
        sale.setTax(List.of(new LineTax(1, Money.ofCents(1485)), new LineTax(2, Money.ofCents(248))));
        sale.complete();
        sale.reduceStock();
        Money total = sale.getTotal();
        sale.setPayment(byCard ? new CreditCardPayment(total, NOW, "4242", "AUTH-7", "PAY-REF-1")
                : new CashPayment(total, NOW, Money.ofCents(25000)));
        return sale;
    }

    private void save(Transaction t, AccountingRecord record) {
        repo.saveCompleted(t, record);
    }

    private void saveSale(Sale sale) {
        save(sale, sale.createAccountingRecord());
    }

    // ---- numbers ----

    @Test
    void theNextTransactionIDIsTheRegisterAndTheNextNumber() {
        assertEquals("R01-000003", repo.nextTransactionID());
        assertEquals("R01-000004", repo.nextTransactionID());
    }

    @Test
    void theNextCustomerIDHasItsOwnCounter() {
        assertEquals("R01-C000002", repo.nextCustomerID());
        assertEquals("R01-000003", repo.nextTransactionID());
    }

    @Test
    void anUnknownRegisterHasNoNumbers() {
        assertThrows(IllegalStateException.class, () -> new SqliteTransactionRepository(db, "R99").nextTransactionID());
    }

    // ---- save a sale ----

    @Test
    void savesASaleWithItsLinesPaymentStockAndAccountingRecord() {
        Sale sale = paidSale("R01-000003", false);
        saveSale(sale);
        assertEquals("SALE", LocalTestDb.text(db, "SELECT type FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals("R01-S0001", LocalTestDb.text(db, "SELECT session_id FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals(sale.getTotal().cents(), LocalTestDb.count(db, "SELECT total_cents FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals(2, LocalTestDb.count(db, "SELECT count(*) FROM sale_line WHERE transaction_id = 'R01-000003'"));
        assertEquals("E-200", LocalTestDb.text(db, "SELECT price_overridden_by FROM sale_line WHERE transaction_id = 'R01-000003' AND line_no = 2"));
        assertEquals(3000, LocalTestDb.count(db, "SELECT unit_price_cents FROM sale_line WHERE transaction_id = 'R01-000003' AND line_no = 2"));
        assertEquals(25000, LocalTestDb.count(db, "SELECT cash_tendered_cents FROM payment WHERE transaction_id = 'R01-000003'"));
        assertEquals(2, LocalTestDb.count(db, "SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals(9, LocalTestDb.count(db, "SELECT stock_level FROM product WHERE item_id = 'P-1002'"));
        assertEquals("R01-000003", LocalTestDb.text(db, "SELECT last_transaction_id FROM register_state WHERE register_id = 'R01'"));
        assertEquals(3, LocalTestDb.count(db, "SELECT count(*) FROM accounting_queue"));
        assertEquals("R01-000003", LocalTestDb.text(db, "SELECT record_id FROM store_sync_list WHERE kind = 'TRANSACTION' ORDER BY seq DESC LIMIT 1"));
    }

    @Test
    void theStockLevelNeverGoesBelowZero() {
        Sale sale = new Sale("R01-000003", NOW);
        sale.addLineItem(items.findProduct("P-1001").orElseThrow(), 9);
        sale.setTax(List.of(new LineTax(1, Money.ofCents(100))));
        sale.complete();
        sale.setPayment(new CashPayment(sale.getTotal(), NOW, sale.getTotal()));
        saveSale(sale);
        assertEquals(0, LocalTestDb.count(db, "SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
    }

    @Test
    void aSaleReadBackIsTheSameSale() {
        Sale sale = paidSale("R01-000003", true);
        saveSale(sale);
        Sale read = assertInstanceOf(Sale.class, repo.find("R01-000003").orElseThrow());
        assertEquals(2, read.lines().size());
        assertEquals(Money.ofCents(8999), read.lines().get(0).getUnitPrice());
        assertEquals(Money.ofCents(3000), read.lines().get(1).getUnitPrice());
        assertEquals("E-200", read.lines().get(1).getPriceApprovedBy().getEmployeeID());
        assertEquals(sale.getSubtotal(), read.getSubtotal());
        assertEquals(sale.getTax(), read.getTax());
        assertEquals(sale.getTotal(), read.getTotal());
        assertTrue(read.isComplete());
        assertTrue(read.isPaid());
        CreditCardPayment card = assertInstanceOf(CreditCardPayment.class, read.getPayment());
        assertEquals("4242", card.getLast4());
        assertEquals("AUTH-7", card.getAuthorizationCode());
        Receipt before = sale.getReceipt();
        Receipt after = read.getReceipt();
        assertEquals(before.getTotal(), after.getTotal());
        assertEquals(before.getLines(), after.getLines());
        assertEquals(before.getAuthorizationCode(), after.getAuthorizationCode());
    }

    @Test
    void aSaleSoldAtAnEarlierPriceKeepsThatPriceWhenTheCatalogChanges() {
        repoSale();
        db.inTransaction(c -> SqliteDatabase.update(c, "UPDATE product SET price_cents = 99999 WHERE item_id = 'P-1001'"));
        Sale read = assertInstanceOf(Sale.class, repo.find("R01-000001").orElseThrow());
        assertEquals(Money.ofCents(8999), read.lines().get(0).getUnitPrice());
    }

    private void repoSale() {
        assertTrue(repo.find("R01-000001").isPresent());
    }

    @Test
    void findsTheSaleOfTheTestData() {
        Sale sale = assertInstanceOf(Sale.class, repo.find("R01-000001").orElseThrow());
        assertEquals(2, sale.lines().size());
        assertEquals(Money.ofCents(742), sale.lines().get(0).getTax());
        assertEquals(Money.ofCents(13476), sale.getTotal());
        CashPayment cash = assertInstanceOf(CashPayment.class, sale.getPayment());
        assertEquals(Money.ofCents(14000), cash.getAmountTendered());
        assertEquals(Money.ofCents(524), cash.getChangeDue());
    }

    @Test
    void anUnknownTransactionIsNotFound() {
        assertTrue(repo.find("R01-009999").isEmpty());
    }

    // ---- what is refused ----

    @Test
    void aTransactionThatIsNotCompleteIsNotSaved() {
        Sale open = new Sale("R01-000003", NOW);
        assertThrows(IllegalStateException.class, () -> repo.saveCompleted(open, null));
    }

    @Test
    void aTransactionNeedsAnOpenSession() {
        SqliteDatabase empty = LocalTestDb.empty();
        Sale sale = paidSale("R01-000003", false);
        assertThrows(IllegalStateException.class, () -> new SqliteTransactionRepository(empty, "R01").saveCompleted(sale, sale.createAccountingRecord()));
    }

    @Test
    void theSameTransactionCannotBeSavedTwice() {
        Sale sale = paidSale("R01-000003", false);
        saveSale(sale);
        assertThrows(StorageException.class, () -> saveSale(sale));
        assertEquals(3, LocalTestDb.count(db, "SELECT count(*) FROM accounting_queue"));
    }

    @Test
    void ifTheAccountingRecordFailsNothingOfTheTransactionIsSaved() {
        Sale sale = paidSale("R01-000003", false);
        AccountingRecord duplicate = new AccountingRecord("R01-000001", "SALE", NOW, Money.ZERO, Money.ZERO, Money.ZERO, false,
                TenderType.CASH, null);
        assertThrows(StorageException.class, () -> save(sale, duplicate));
        assertEquals(2, LocalTestDb.count(db, "SELECT count(*) FROM pos_transaction"));
        assertEquals(0, LocalTestDb.count(db, "SELECT count(*) FROM sale_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(4, LocalTestDb.count(db, "SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals("R01-000002", LocalTestDb.text(db, "SELECT last_transaction_id FROM register_state WHERE register_id = 'R01'"));
    }

    // ---- returns ----

    private Return returnOf(Sale sale, String id, String itemID, int quantity, ItemCondition condition, RefundOutcome outcome) {
        Return ret = new Return(id);
        ret.setSale(sale, repo.returnedQuantities(sale.getReceiptNumber()));
        ret.addLineItem(itemID, quantity, condition);
        ret.addRefund(outcome);
        ret.setDateTime(NOW.plusSeconds(60));
        return ret;
    }

    @Test
    void savesAReturnWithItsLinesRefundAndRestock() {
        Sale sale = assertInstanceOf(Sale.class, repo.find("R01-000001").orElseThrow());
        Return ret = returnOf(sale, "R01-000003", "P-1001", 1, ItemCondition.RESELLABLE, RefundOutcome.cashPaid(true));
        save(ret, ret.complete());
        assertEquals("RETURN", LocalTestDb.text(db, "SELECT type FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals("R01-000001", LocalTestDb.text(db, "SELECT original_transaction_id FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals("RESELLABLE", LocalTestDb.text(db, "SELECT condition FROM return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(8999 + 742, LocalTestDb.count(db, "SELECT refund_cents FROM return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals("CASH_PAID", LocalTestDb.text(db, "SELECT status FROM refund_status WHERE refund_id = 'R01-000003-R' AND status_no = 1"));
        assertEquals("CASH", LocalTestDb.text(db, "SELECT tender FROM refund WHERE transaction_id = 'R01-000003'"));
        assertEquals(5, LocalTestDb.count(db, "SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals(Map.of(1, 1), repo.returnedQuantities("R01-000001"));
    }

    @Test
    void aDamagedItemIsNotPutBackInStock() {
        Sale sale = assertInstanceOf(Sale.class, repo.find("R01-000001").orElseThrow());
        Return ret = returnOf(sale, "R01-000003", "P-1002", 1, ItemCondition.DAMAGED, RefundOutcome.cashPaid(true));
        save(ret, ret.complete());
        assertEquals(10, LocalTestDb.count(db, "SELECT stock_level FROM product WHERE item_id = 'P-1002'"));
    }

    @Test
    void theQuantitiesAlreadyReturnedAreAddedUp() {
        Sale sale = assertInstanceOf(Sale.class, repo.find("R01-000001").orElseThrow());
        Return first = returnOf(sale, "R01-000003", "P-1001", 1, ItemCondition.RESELLABLE, RefundOutcome.cashPaid(true));
        save(first, first.complete());
        Sale again = assertInstanceOf(Sale.class, repo.find("R01-000001").orElseThrow());
        Return second = returnOf(again, "R01-000004", "P-1002", 1, ItemCondition.RESELLABLE, RefundOutcome.cashPaid(true));
        save(second, second.complete());
        assertEquals(Map.of(1, 1, 2, 1), repo.returnedQuantities("R01-000001"));
        assertTrue(repo.returnedQuantities("R01-000002").isEmpty());
    }

    @Test
    void aReturnOfASaleOfAnotherRegisterIsSaved() {
        Sale other = paidSale("R02-000153", false);
        Return ret = returnOf(other, "R01-000003", "P-1001", 1, ItemCondition.RESELLABLE, RefundOutcome.cashPaid(true));
        save(ret, ret.complete());
        assertEquals(Map.of(1, 1), repo.returnedQuantities("R02-000153"));
        assertEquals("R02-000153", LocalTestDb.text(db, "SELECT original_transaction_id FROM return_line WHERE transaction_id = 'R01-000003'"));
    }

    // FR-77: a refund that the Payment Service refused is listed with NEEDS_APPROVAL, not with PENDING, until it is paid in cash
    @Test
    void aRefusedCardRefundIsListedAsNeedsApprovalUntilItIsPaidInCash() {
        Sale card = paidSale("R01-000003", true);
        saveSale(card);
        Return ret = returnOf(card, "R01-000004", "P-1001", 1, ItemCondition.RESELLABLE, RefundOutcome.pending());
        save(ret, ret.complete());
        assertEquals(1, repo.findRefundsInState(RefundState.PENDING, 20, 0).size());
        assertTrue(repo.findRefundsInState(RefundState.NEEDS_APPROVAL, 20, 0).isEmpty());

        repo.addRefundStatus("R01-000004-R", RefundState.NEEDS_APPROVAL, null);
        assertTrue(repo.findPendingRefunds(20, 0).isEmpty());
        List<PendingRefund> refused = repo.findRefundsInState(RefundState.NEEDS_APPROVAL, 20, 0);
        assertEquals(1, refused.size());
        assertEquals("R01-000004", refused.get(0).transactionID());
        assertEquals("RETURN", refused.get(0).kind());

        repo.addRefundStatus("R01-000004-R", RefundState.CASH_PAID, null, "E-200", "Card refused");
        assertTrue(repo.findRefundsInState(RefundState.NEEDS_APPROVAL, 20, 0).isEmpty());
    }

    @Test
    void aCardRefundWithoutAnswerIsPendingUntilItsStatusChanges() {
        Sale card = paidSale("R01-000003", true);
        saveSale(card);
        Return ret = returnOf(card, "R01-000004", "P-1001", 1, ItemCondition.RESELLABLE, RefundOutcome.pending());
        save(ret, ret.complete());
        List<PendingRefund> pending = repo.findPendingRefunds(20, 0);
        assertEquals(1, pending.size());
        assertEquals("R01-000004", pending.get(0).transactionID());
        assertEquals("RETURN", pending.get(0).kind());
        assertEquals("R01-000004-R", pending.get(0).refundID());
        assertEquals(Money.ofCents(ret.refundTotal().cents()), pending.get(0).amount());

        repo.addRefundStatus("R01-000004-R", RefundState.CARD_REFUNDED, "REF-9");
        assertTrue(repo.findPendingRefunds(20, 0).isEmpty());
        assertEquals(2, LocalTestDb.count(db, "SELECT count(*) FROM refund_status WHERE refund_id = 'R01-000004-R'"));
        assertEquals("CARD_REFUNDED", LocalTestDb.text(db, "SELECT status FROM refund_status WHERE refund_id = 'R01-000004-R' AND status_no = 2"));
        assertEquals("R01-000004-R", LocalTestDb.text(db, "SELECT record_id FROM store_sync_list WHERE kind = 'REFUND_STATUS'"));
    }

    @Test
    void theRefundOfASavedReturnIsFoundWithItsLastStateAndAnApprovalIsRecorded() {
        Sale card = paidSale("R01-000003", true);
        saveSale(card);
        Return ret = returnOf(card, "R01-000004", "P-1001", 1, ItemCondition.RESELLABLE, RefundOutcome.pending());
        save(ret, ret.complete());
        RefundRecord found = repo.findRefund("R01-000004").orElseThrow();
        assertEquals("R01-000004-R", found.refundID());
        assertEquals("RETURN", found.transactionType());
        assertEquals(TenderType.CREDIT_CARD, found.tender());
        assertEquals(RefundState.PENDING, found.state());
        assertTrue(repo.findRefund("R01-000001").isEmpty());

        repo.addRefundStatus("R01-000004-R", RefundState.NEEDS_APPROVAL, null);
        repo.addRefundStatus("R01-000004-R", RefundState.CASH_PAID, null, "E-200", "card closed");
        assertEquals(RefundState.CASH_PAID, repo.findRefund("R01-000004").orElseThrow().state());
        assertEquals("E-200", LocalTestDb.text(db, "SELECT approved_by FROM refund_status WHERE refund_id = 'R01-000004-R' AND status_no = 3"));
        assertEquals("card closed", LocalTestDb.text(db, "SELECT approval_reason FROM refund_status WHERE refund_id = 'R01-000004-R' AND status_no = 3"));
    }

    @Test
    void aStatusOfAnUnknownRefundIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> repo.addRefundStatus("R01-009999-R", RefundState.CARD_REFUNDED, null));
    }

    // ---- rentals and customers ----

    private Rental newRental(String id, String serial) {
        Rental rental = new Rental(id, NOW);
        rental.registerNewCustomer(repo.nextCustomerID());
        Item item = items.findItem(serial).orElseThrow();
        rental.addLine(item);
        rental.setPeriod(1, 3);
        rental.setTax(List.of(new LineTax(1, Money.ofCents(619))));
        rental.complete();
        rental.setPayment(new CashPayment(rental.getTotal(), NOW, Money.ofCents(30000)));
        return rental;
    }

    @Test
    void savesARentalWithItsLinesCustomerAndItemStatus() {
        Rental rental = newRental("R01-000003", "KY-0002");
        save(rental, rental.createAccountingRecord());
        assertEquals("RENTAL", LocalTestDb.text(db, "SELECT type FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals("R01-C000002", LocalTestDb.text(db, "SELECT customer_id FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals(1, LocalTestDb.count(db, "SELECT count(*) FROM customer WHERE customer_id = 'R01-C000002'"));
        assertEquals(7500, LocalTestDb.count(db, "SELECT rental_fee_cents FROM rental_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(619, LocalTestDb.count(db, "SELECT fee_tax_cents FROM rental_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(10000, LocalTestDb.count(db, "SELECT deposit_cents FROM rental_line WHERE transaction_id = 'R01-000003'"));
        assertEquals("2026-12-06", LocalTestDb.text(db, "SELECT due_date FROM rental_line WHERE transaction_id = 'R01-000003'"));
        assertEquals("RENTED", LocalTestDb.text(db, "SELECT status FROM item WHERE serial_number = 'KY-0002'"));
    }

    @Test
    void theTaxOfARentalWithSeveralLinesIsSharedAndAddsUp() {
        db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT INTO item (serial_number, item_id, status, is_active) VALUES ('KY-0003', 'P-2001', 'AVAILABLE', 1)"));
        Rental rental = new Rental("R01-000003", NOW);
        rental.setCustomer(repo.findCustomer("R01-C000001").orElseThrow());
        rental.addLine(items.findItem("KY-0002").orElseThrow());
        rental.addLine(items.findItem("KY-0003").orElseThrow());
        rental.setPeriod(1, 1);
        rental.setPeriod(2, 3);
        rental.setTax(List.of(new LineTax(1, Money.ofCents(100)), new LineTax(2, Money.ofCents(300))));
        rental.complete();
        rental.setPayment(new CashPayment(rental.getTotal(), NOW, rental.getTotal()));
        save(rental, rental.createAccountingRecord());
        assertEquals(400, LocalTestDb.count(db, "SELECT sum(fee_tax_cents) FROM rental_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(100, LocalTestDb.count(db, "SELECT fee_tax_cents FROM rental_line WHERE transaction_id = 'R01-000003' AND line_no = 1"));
    }

    @Test
    void aRentalReadBackHasItsLinesAndCustomer() {
        Rental rental = assertInstanceOf(Rental.class, repo.find("R01-000002").orElseThrow());
        assertEquals("R01-C000001", rental.customer().getCustomerID());
        assertEquals(1, rental.lines().size());
        assertEquals("KY-0001", rental.lines().get(0).item().getSerialNumber());
        assertEquals(3, rental.lines().get(0).rentalPeriodDays());
        assertEquals(Money.ofCents(7500), rental.lines().get(0).rentalFee());
        assertEquals(Money.ofCents(10000), rental.lines().get(0).deposit());
        assertEquals(Money.ofCents(18119), rental.getTotal());
        assertFalse(rental.lines().get(0).isClosed());
        assertTrue(rental.isPaid());
    }

    @Test
    void findsTheOpenRentalsOfACustomerAndOfAnItem() {
        assertEquals(1, repo.findOpenRentalsOfCustomer("R01-C000001").size());
        assertEquals("R01-000002", repo.findOpenRentalOfItem("KY-0001").orElseThrow().transactionID());
        assertTrue(repo.findOpenRentalOfItem("KY-0002").isEmpty());
        assertTrue(repo.findOpenRentalsOfCustomer("R01-C000099").isEmpty());
    }

    @Test
    void aRentalWhoseLineWasReturnedIsNotOpenAnyMore() {
        db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT INTO pos_transaction (transaction_id, type, session_id, created_at, subtotal_cents, tax_cents, total_cents, is_complete,"
                        + " tax_to_correct) VALUES ('R01-000003', 'RENTAL_RETURN', 'R01-S0001', '2026-12-04T09:00:00Z', 0, 0, 10000, 1, 0)"));
        db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT INTO rental_return_line (transaction_id, line_no, rental_transaction_id, rental_line_no, returned_at, condition,"
                        + " days_late, late_fee_cents, late_fee_tax_cents, amount_kept_cents, amount_due_cents, refund_total_cents)"
                        + " VALUES ('R01-000003', 1, 'R01-000002', 1, '2026-12-04T09:00:00Z', 'UNDAMAGED', 0, 0, 0, 0, 0, 10000)"));
        assertTrue(repo.findOpenRentalOfItem("KY-0001").isEmpty());
        assertTrue(repo.findOpenRentalsOfCustomer("R01-C000001").isEmpty());
        Rental rental = assertInstanceOf(Rental.class, repo.find("R01-000002").orElseThrow());
        assertTrue(rental.lines().get(0).isClosed());
    }

    @Test
    void findsACustomerOfThisRegister() {
        assertEquals("R01-C000001", repo.findCustomer("R01-C000001").orElseThrow().getCustomerID());
        assertTrue(repo.findCustomer("R01-C000099").isEmpty());
    }

    // ---- open authorizations ----

    @Test
    void keepsTheOpenAuthorizationsUntilTheyAreVoided() {
        assertTrue(repo.findOpenAuthorizations().isEmpty());
        repo.saveOpenAuthorization("R01-000003", "PAY-1");
        repo.saveOpenAuthorization("R01-000004", "PAY-2");
        assertEquals(List.of("R01-000003", "R01-000004"), repo.findOpenAuthorizations());
        repo.deleteOpenAuthorization("R01-000003");
        assertEquals(List.of("R01-000004"), repo.findOpenAuthorizations());
        repo.deleteOpenAuthorization("R01-009999");
        assertEquals(1, repo.findOpenAuthorizations().size());
    }

    // ---- last receipt ----

    @Test
    void theLastReceiptOfTheTestDataIsTheRental() {
        assertEquals("R01-000002", repo.lastReceipt().orElseThrow().getNumber());
        assertEquals("RENTAL", repo.lastReceipt().orElseThrow().getType());
    }

    @Test
    void theLastReceiptChangesWithEveryNewTransaction() {
        Sale sale = paidSale("R01-000003", false);
        saveSale(sale);
        Receipt last = repo.lastReceipt().orElseThrow();
        assertEquals("R01-000003", last.getNumber());
        assertEquals(sale.getTotal(), last.getTotal());
        Return ret = returnOf(sale, "R01-000004", "P-1001", 1, ItemCondition.RESELLABLE, RefundOutcome.cashPaid(true));
        save(ret, ret.complete());
        Receipt afterReturn = repo.lastReceipt().orElseThrow();
        assertEquals("R01-000004", afterReturn.getNumber());
        assertEquals("RETURN", afterReturn.getType());
        assertEquals("R01-000003", afterReturn.getOriginalReceiptNumber());   // FR-29, also on a reprint
        assertNull(last.getOriginalReceiptNumber());
        assertEquals(TenderType.CASH, afterReturn.getTender());
        assertEquals(1, afterReturn.getLines().size());
        assertEquals("Tent 2 persons", afterReturn.getLines().get(0).description());
        assertEquals("RETURN", repo.findReceipt("R01-000004").orElseThrow().getType());                   // S-06 asks by number (FR-29)
        assertEquals("SALE", repo.findReceipt("R01-000003").orElseThrow().getType());
        assertTrue(repo.findReceipt("R01-999999").isEmpty());
    }

    @Test
    void thereIsNoLastReceiptWithoutATransaction() {
        assertTrue(new SqliteTransactionRepository(LocalTestDb.empty(), "R01").lastReceipt().isEmpty());
    }

    // ---- rental returns ----

    private RentalLineItem openLine() {
        Rental rental = assertInstanceOf(Rental.class, repo.find("R01-000002").orElseThrow());
        return rental.lines().get(0);
    }

    private CompletedRentalReturn rentalReturn(String id, ItemCondition condition) {
        return new CompletedRentalReturn(id, NOW.plusSeconds(120), openLine(), condition);
    }

    private void save(Transaction t) {
        repo.saveCompleted(t, t.createAccountingRecord());
    }

    @Test
    void theRentalAndTheLineOfTheReadBackRentalAreWhatTheReturnNeeds() {
        RentalLineItem line = openLine();
        assertEquals("R01-000002", line.rentalTransactionID());
        assertEquals(1, line.lineNumber());
    }

    @Test
    void savesARentalReturnWithItsLineItsRefundAndTheItemAvailableAgain() {
        CompletedRentalReturn rr = rentalReturn("R01-000003", ItemCondition.UNDAMAGED)
                .late(1, Money.ofCents(2500), Money.ofCents(206))
                .amounts(Money.ofCents(2706), Money.ofCents(7294), new com.newera.pos.domain.payments.Refund(TenderType.CASH,
                        Money.ofCents(7294), RefundState.CASH_PAID, null))
                .withTotal(Money.ofCents(2706));
        save(rr);
        assertEquals("RENTAL_RETURN", LocalTestDb.text(db, "SELECT type FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals("R01-C000001", LocalTestDb.text(db, "SELECT customer_id FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals(2706, LocalTestDb.count(db, "SELECT total_cents FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals("R01-000002", LocalTestDb.text(db, "SELECT rental_transaction_id FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(1, LocalTestDb.count(db, "SELECT rental_line_no FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals("UNDAMAGED", LocalTestDb.text(db, "SELECT condition FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(1, LocalTestDb.count(db, "SELECT days_late FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(2500, LocalTestDb.count(db, "SELECT late_fee_cents FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(206, LocalTestDb.count(db, "SELECT late_fee_tax_cents FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(7294, LocalTestDb.count(db, "SELECT refund_total_cents FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(0, LocalTestDb.count(db, "SELECT amount_kept_cents FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(7294, LocalTestDb.count(db, "SELECT amount_cents FROM refund WHERE refund_id = 'R01-000003-R'"));
        assertEquals("CASH_PAID", LocalTestDb.text(db, "SELECT status FROM refund_status WHERE refund_id = 'R01-000003-R'"));
        assertEquals("AVAILABLE", LocalTestDb.text(db, "SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        assertEquals("R01-000003", LocalTestDb.text(db, "SELECT last_transaction_id FROM register_state WHERE register_id = 'R01'"));
        assertEquals(1, LocalTestDb.count(db, "SELECT count(*) FROM store_sync_list WHERE kind = 'TRANSACTION' AND record_id = 'R01-000003'"));
        assertEquals(1, LocalTestDb.count(db, "SELECT count(*) FROM accounting_queue WHERE transaction_id = 'R01-000003'"));
    }

    // TC-UC5-27: UC5 ext. 11a: the receipt of the rental return can be printed again, with the lines of the first print
    @Test
    void theLastReceiptOfARentalReturnHasTheDepositTheLateFeeAndTheRefund() {
        CompletedRentalReturn rr = rentalReturn("R01-000003", ItemCondition.UNDAMAGED)
                .late(2, Money.ofCents(5000), Money.ofCents(412)).amounts(Money.ZERO, Money.ofCents(4588), null);
        save(rr);
        Receipt last = repo.lastReceipt().orElseThrow();
        assertEquals("R01-000003", last.getNumber());
        assertEquals("RENTAL_RETURN", last.getType());
        assertEquals(List.of("Deposit Kayak (rental) KY-0001", "Late fee, days", "Deposit refunded"),
                last.getLines().stream().map(Receipt.Line::description).toList());
        assertEquals(Money.ofCents(2500), last.getLines().get(1).unitPrice());
        assertEquals(Money.ofCents(4588), last.getLines().get(2).subtotal());
        assertEquals(Money.ofCents(412), last.getTax());
        assertEquals("RENTAL_RETURN", repo.findReceipt("R01-000003").orElseThrow().getType());            // S-06 asks by number
    }

    @Test
    void theRentalIsNotOpenAnyMoreAfterItsReturn() {
        assertEquals(1, repo.findOpenRentalsOfCustomer("R01-C000001").size());
        assertTrue(repo.findOpenRentalOfItem("KY-0001").isPresent());
        save(rentalReturn("R01-000003", ItemCondition.UNDAMAGED));
        assertTrue(repo.findOpenRentalsOfCustomer("R01-C000001").isEmpty());
        assertTrue(repo.findOpenRentalOfItem("KY-0001").isEmpty());
    }

    @Test
    void aDamagedItemGoesUnderMaintenanceWithTheDamageNoteAndTheManagerWhoConfirmed() {
        CompletedRentalReturn rr = rentalReturn("R01-000003", ItemCondition.DAMAGED)
                .damaged("Crack in the hull", Money.ofCents(4000), MANAGER)
                .amounts(Money.ZERO, Money.ofCents(6000), null);
        save(rr);
        assertEquals("UNDER_MAINTENANCE", LocalTestDb.text(db, "SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        assertEquals("Crack in the hull", LocalTestDb.text(db, "SELECT damage_note FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals("E-200", LocalTestDb.text(db, "SELECT confirmed_by FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(4000, LocalTestDb.count(db, "SELECT amount_kept_cents FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(0, LocalTestDb.count(db, "SELECT count(*) FROM refund WHERE transaction_id = 'R01-000003'"));
    }

    @Test
    void aRentalReturnWithTheLateFeeSavesItsAmountsAndTheOnesUc5HasNotSetAreZero() {
        CompletedRentalReturn rr = rentalReturn("R01-000003", ItemCondition.UNDAMAGED).late(2, Money.ofCents(5000), Money.ofCents(412));
        save(rr);
        assertEquals(5000, LocalTestDb.count(db, "SELECT subtotal_cents FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals(412, LocalTestDb.count(db, "SELECT tax_cents FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals(5412, LocalTestDb.count(db, "SELECT total_cents FROM pos_transaction WHERE transaction_id = 'R01-000003'"));
        assertEquals(0, LocalTestDb.count(db, "SELECT amount_due_cents FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
        assertEquals(0, LocalTestDb.count(db, "SELECT refund_total_cents FROM rental_return_line WHERE transaction_id = 'R01-000003'"));
    }

    @Test
    void aRentalReturnWithoutALineOrWithoutAConditionIsRefusedAndNothingIsSaved() {
        assertThrows(IllegalStateException.class, () -> save(new CompletedRentalReturn("R01-000003", NOW, null, ItemCondition.UNDAMAGED)));
        assertThrows(IllegalStateException.class, () -> save(new CompletedRentalReturn("R01-000003", NOW, openLine(), null)));
        assertEquals(2, LocalTestDb.count(db, "SELECT count(*) FROM pos_transaction"));
        assertEquals("RENTED", LocalTestDb.text(db, "SELECT status FROM item WHERE serial_number = 'KY-0001'"));
    }

    @Test
    void aRentalLineCanBeReturnedOnlyOnce() {
        save(rentalReturn("R01-000003", ItemCondition.UNDAMAGED));
        assertThrows(StorageException.class, () -> save(rentalReturn("R01-000004", ItemCondition.UNDAMAGED)));
        assertEquals(3, LocalTestDb.count(db, "SELECT count(*) FROM pos_transaction"));
    }
}
