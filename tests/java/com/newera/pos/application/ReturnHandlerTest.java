package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.QuantitiesResult;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.application.interfaces.TransactionResult;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Return;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.domain.transactions.Transaction;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** Unit tests of ReturnHandler (UC2): contracts 5, 6, 7, 36 and 37, with fakes of the storage (DC-01). */
class ReturnHandlerTest {

    static final ZoneId ZONE = ZoneId.systemDefault();
    static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
    static final Clock CLOCK = Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);

    /** An open session of the cashier C7: the end time is empty. */
    static class OpenSession extends CashierSession {
        OpenSession() {
            super("S1", new Employee("C7", "Carlos", EmployeeRole.CASHIER, true), Instant.parse("2026-12-08T01:00:00Z"),
                    Money.ofCents(10000));
        }
    }

    /** 3 notebooks at 10.00 and 2 pens at 5.00 with a tax of 10 %: a notebook is refunded 11.00, a pen 5.50. */
    static Sale saleOf(LocalDate day) {
        Sale sale = new Sale("R01-000042", day.atStartOfDay(ZONE).toInstant());
        sale.addLineItem(new ProductDescription("1001", "Notebook", Money.ofCents(1000), 25, 5, false, Money.ZERO,
                Money.ZERO), 3);
        sale.addLineItem(new ProductDescription("1002", "Pen", Money.ofCents(500), 40, 5, false, Money.ZERO,
                Money.ZERO), 2);
        sale.applyDefaultTaxRate(new BigDecimal("0.10"));
        sale.complete();
        sale.setPayment(new CashPayment(sale.getTotal(), sale.getDateTime(), sale.getTotal()));
        return sale;
    }

    /** What the storage answers; a test changes what it needs. */
    static class Setup {
        Sale localSale;
        TransactionResult remoteTransaction = TransactionResult.notFound();
        Map<Integer, Integer> localReturned = new HashMap<>();
        QuantitiesResult remoteReturned = QuantitiesResult.found(Map.of());
        final CashierSession session = new OpenSession();
        DrawerStatus drawerAnswer = DrawerStatus.OPENED;
        PrinterStatus printerAnswer = PrinterStatus.READY;
        PaymentMethod methodOfTheSale;
        List<String> drawerOpenings = new ArrayList<>();
        List<Receipt> printed = new ArrayList<>();
        List<Transaction> saved = new ArrayList<>();
        List<AccountingRecord> records = new ArrayList<>();

        ReturnHandler handler() {
            TransactionRepository transactions = fake(TransactionRepository.class, Map.of(
                    "nextTransactionID", a -> "R01-000007",
                    "find", a -> Optional.ofNullable(localSale),
                    "returnedQuantities", a -> localReturned,
                    "saveCompleted", a -> {
                        saved.add((Transaction) a[0]);
                        records.add((AccountingRecord) a[1]);
                        return null;
                    }));
            StoreDatabaseSync sync = fake(StoreDatabaseSync.class, Map.of(
                    "findTransaction", a -> remoteTransaction,
                    "returnedQuantities", a -> remoteReturned));
            CashDrawer drawer = (reason, employeeID) -> {
                drawerOpenings.add(reason + ":" + employeeID);
                return drawerAnswer;
            };
            PaymentMethod cash = methodOfTheSale != null ? methodOfTheSale
                    : new CashPaymentMethod(drawer, () -> "C7", CLOCK);
            ReceiptPrinter printer = receipt -> {
                printed.add(receipt);
                return printerAnswer;
            };
            return new ReturnHandler(session, transactions, sync, CLOCK, new PaymentMethods(List.of(cash)), printer);
        }
    }

    @SuppressWarnings("unchecked")
    static <T> T fake(Class<T> type, Map<String, Function<Object[], Object>> answers) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            Function<Object[], Object> answer = answers.get(method.getName());
            if (answer == null) {
                throw new UnsupportedOperationException("not expected in this test: " + method.getName());
            }
            return answer.apply(args);
        });
    }

    // TC-UC2-11: a new return gets the next transaction ID and belongs to the session, not complete, FR-20
    @Test
    void makeNewReturnCreatesAReturnOfTheSession() {
        Setup s = new Setup();
        String id = s.handler().makeNewReturn();

        assertEquals("R01-000007", id);
        assertEquals(1, s.session.getTransactions().size());
        Return r = (Return) s.session.getTransactions().get(0);
        assertEquals("R01-000007", r.transactionID());
        assertFalse(r.isComplete());
    }

    // TC-UC2-12: cancelling a return that is not confirmed removes it from the session, FR-24, Contract 36
    @Test
    void cancelReturnRemovesTheReturnFromTheSession() {
        Setup s = new Setup();
        ReturnHandler handler = s.handler();
        handler.makeNewReturn();

        handler.cancelReturn();

        assertTrue(s.session.getTransactions().isEmpty());
    }

    // TC-UC2-13: there is nothing to cancel when no return is active
    @Test
    void cancelWithoutAReturnIsRefused() {
        assertThrows(IllegalStateException.class, () -> new Setup().handler().cancelReturn());
    }

    @Test
    void secondCancelIsRefused() {
        ReturnHandler handler = new Setup().handler();
        handler.makeNewReturn();
        handler.cancelReturn();
        assertThrows(IllegalStateException.class, handler::cancelReturn);
    }

    // TC-UC2-23: a sale of this register is read locally; the quantity already returned is the larger of
    // this register and the other registers (main scenario, steps 4 and 5, FR-21)
    @Test
    void findSaleOfThisRegister() {
        Setup s = new Setup();
        s.localSale = saleOf(TODAY.minusDays(2));
        s.localReturned.put(1, 1);
        s.remoteReturned = QuantitiesResult.found(Map.of(1, 2, 2, 1));
        ReturnHandler handler = s.handler();
        handler.makeNewReturn();

        SaleView view = handler.findSale("R01-000042");

        assertTrue(view.isFound());
        assertEquals("R01-000042", view.receiptNumber());
        assertEquals(2, view.lines().size());
        assertEquals(new SaleView.Line(1, "1001", "Notebook", 3, 2), view.lines().get(0));
        assertEquals(new SaleView.Line(2, "1002", "Pen", 2, 1), view.lines().get(1));
    }

    // TC-UC2-24: a sale of another register is asked to the store database, FR-21
    @Test
    void findSaleOfAnotherRegister() {
        Setup s = new Setup();
        s.remoteTransaction = TransactionResult.found(saleOf(TODAY.minusDays(1)));
        ReturnHandler handler = s.handler();
        handler.makeNewReturn();

        assertTrue(handler.findSale("R01-000042").isFound());
    }

    // TC-UC2-25: no sale with this receipt number, ext. 4a
    @Test
    void findSaleNotFound() {
        Setup s = new Setup();
        ReturnHandler handler = s.handler();
        handler.makeNewReturn();

        assertEquals(SaleView.Status.NOT_FOUND, handler.findSale("R01-999999").status());
    }

    // TC-UC2-26: the sale is at another register and the store database does not answer: the return is refused,
    // review #70 E-2
    @Test
    void findSaleWhenTheStoreDatabaseDoesNotAnswer() {
        Setup s = new Setup();
        s.remoteTransaction = TransactionResult.notAvailable();
        ReturnHandler handler = s.handler();
        handler.makeNewReturn();

        assertEquals(SaleView.Status.SALE_NOT_AVAILABLE, handler.findSale("R01-000042").status());
    }

    // TC-UC2-27: the quantities returned at the other registers are not known: the return is refused, E-2
    @Test
    void findSaleWhenTheReturnedQuantitiesAreNotKnown() {
        Setup s = new Setup();
        s.localSale = saleOf(TODAY);
        s.remoteReturned = QuantitiesResult.notAvailable();
        ReturnHandler handler = s.handler();
        handler.makeNewReturn();

        assertEquals(SaleView.Status.SALE_NOT_AVAILABLE, handler.findSale("R01-000042").status());
        // the sale was not linked to the return: no line can be entered
        assertThrows(IllegalStateException.class,
                () -> handler.enterReturnItem("1001", 1, ItemCondition.RESELLABLE));
    }

    // TC-UC2-28: a sale older than 30 days is refused, ext. 5a, BR-07
    @Test
    void findSaleOlderThanTheRefundPeriod() {
        Setup s = new Setup();
        s.localSale = saleOf(TODAY.minusDays(31));
        ReturnHandler handler = s.handler();
        handler.makeNewReturn();

        assertEquals(SaleView.Status.TOO_OLD, handler.findSale("R01-000042").status());
    }

    // TC-UC2-29: a return line gives its refund value and the refund total, FR-22, FR-23
    @Test
    void enterReturnItem() {
        ReturnHandler handler = foundSale(new Setup());

        ReturnLineResult first = handler.enterReturnItem("1001", 2, ItemCondition.RESELLABLE);
        assertTrue(first.isOk());
        assertEquals(1, first.lineNumber());
        assertEquals("Notebook", first.description());
        assertEquals(Money.ofCents(2200), first.refundValue());
        assertEquals(Money.ofCents(2200), first.refundTotal());

        ReturnLineResult second = handler.enterReturnItem("1002", 1, ItemCondition.NOT_RESELLABLE);
        assertEquals(2, second.lineNumber());
        assertEquals(Money.ofCents(2750), second.refundTotal());
    }

    // TC-UC2-30: an item that is not in the sale, or too many items, add no line, ext. 6a
    @Test
    void enterReturnItemRefused() {
        ReturnHandler handler = foundSale(new Setup());

        assertEquals(ReturnLineResult.Status.NOT_IN_SALE,
                handler.enterReturnItem("9999", 1, ItemCondition.RESELLABLE).status());
        ReturnLineResult tooMany = handler.enterReturnItem("1001", 4, ItemCondition.RESELLABLE);
        assertEquals(ReturnLineResult.Status.QUANTITY_TOO_LARGE, tooMany.status());
        assertEquals(3, tooMany.quantityLeft());
    }

    // TC-UC2-31: removing a line gives the new refund total, FR-22, Contract 37
    @Test
    void removeReturnItem() {
        ReturnHandler handler = foundSale(new Setup());
        handler.enterReturnItem("1001", 2, ItemCondition.RESELLABLE);
        handler.enterReturnItem("1002", 1, ItemCondition.RESELLABLE);

        assertEquals(Money.ofCents(550), handler.removeReturnItem(1));
    }

    @Test
    void operationsNeedAReturn() {
        ReturnHandler handler = new Setup().handler();
        assertThrows(IllegalStateException.class, () -> handler.findSale("R01-000042"));
        assertThrows(IllegalStateException.class, () -> handler.removeReturnItem(1));
    }

    // TC-UC2-36: main scenario: a sale paid in cash is refunded in cash: the drawer opens for the cashier, the return is
    // saved once with its Accounting record, the stock is back for the resellable item only, the receipt is printed
    @Test
    void confirmReturnRefundsInCash() {
        Setup s = new Setup();
        ReturnHandler handler = foundSale(s);
        handler.enterReturnItem("1001", 2, ItemCondition.RESELLABLE);
        handler.enterReturnItem("1002", 1, ItemCondition.NOT_RESELLABLE);

        ConfirmResult result = handler.confirmReturn();

        assertTrue(result.isSaved());
        assertEquals(RefundState.CASH_PAID, result.refund());
        assertEquals("R01-000007", result.receiptNumber());
        assertEquals(PrinterStatus.READY, result.printerStatus());
        assertEquals(DrawerStatus.OPENED, result.drawerStatus());
        assertEquals(List.of("CASH_REFUND:C7"), s.drawerOpenings);

        assertEquals(1, s.saved.size());
        Return saved = (Return) s.saved.get(0);
        assertTrue(saved.isComplete());
        assertEquals(Money.ofCents(2750), saved.getTotal());
        assertEquals(Money.ofCents(250), saved.getTax());
        assertEquals(Money.ofCents(2500), saved.getSubtotal());
        assertEquals(Money.ofCents(2750), saved.cashRefunded());
        assertEquals(1, s.records.size());
        assertEquals("RETURN", s.records.get(0).getType());
        // 25 in stock + 2 returned notebooks; the damaged pen is not put back (40)
        assertEquals(27, s.localSale.findLine("1001").getProduct().getStockLevel());
        assertEquals(40, s.localSale.findLine("1002").getProduct().getStockLevel());
        assertEquals(1, s.printed.size());
    }

    // TC-UC2-37: a printer that fails does not undo the return, IR-13
    @Test
    void printerErrorDoesNotUndoTheReturn() {
        Setup s = new Setup();
        s.printerAnswer = PrinterStatus.NO_PAPER;
        ReturnHandler handler = foundSale(s);
        handler.enterReturnItem("1001", 1, ItemCondition.RESELLABLE);

        ConfirmResult result = handler.confirmReturn();

        assertTrue(result.isSaved());
        assertEquals(PrinterStatus.NO_PAPER, result.printerStatus());
        assertEquals(1, s.saved.size());
    }

    // IR-14: a drawer that does not open is reported, the return is saved
    @Test
    void drawerErrorIsReported() {
        Setup s = new Setup();
        s.drawerAnswer = DrawerStatus.ERROR;
        ReturnHandler handler = foundSale(s);
        handler.enterReturnItem("1001", 1, ItemCondition.RESELLABLE);

        ConfirmResult result = handler.confirmReturn();

        assertEquals(DrawerStatus.ERROR, result.drawerStatus());
        assertEquals(1, s.saved.size());
    }

    // TC-UC2-38: a return without a line cannot be confirmed (409 "Enter an item")
    @Test
    void confirmWithoutLines() {
        Setup s = new Setup();
        ReturnHandler handler = foundSale(s);

        assertEquals(ConfirmResult.Status.NO_LINES, handler.confirmReturn().status());
        assertTrue(s.saved.isEmpty());
    }

    // TC-UC2-39: a refund that needs a store manager pays nothing and saves nothing, the return stays open, FR-25
    @Test
    void refundThatNeedsApprovalSavesNothing() {
        Setup s = new Setup();
        s.methodOfTheSale = new PaymentMethod() {
            @Override
            public TenderType tenderType() {
                return TenderType.CASH;
            }

            @Override
            public PaymentOutcome pay(Transaction t, Money amount) {
                throw new AssertionError("not used");
            }

            @Override
            public RefundOutcome refund(Payment original, Money amount, String employeeID) {
                return RefundOutcome.needsApproval("DECLINED");
            }

            @Override
            public void giveUp(Transaction t) {
            }
        };
        ReturnHandler handler = foundSale(s);
        handler.enterReturnItem("1001", 1, ItemCondition.RESELLABLE);

        ConfirmResult result = handler.confirmReturn();

        assertEquals(ConfirmResult.Status.NEEDS_APPROVAL, result.status());
        assertEquals("DECLINED", result.reason());
        assertTrue(s.saved.isEmpty());
        assertTrue(s.printed.isEmpty());
        assertEquals(25, s.localSale.findLine("1001").getProduct().getStockLevel());
    }

    private static ReturnHandler foundSale(Setup s) {
        s.localSale = saleOf(TODAY.minusDays(2));
        ReturnHandler handler = s.handler();
        handler.makeNewReturn();
        assertTrue(handler.findSale("R01-000042").isFound());
        return handler;
    }
}
