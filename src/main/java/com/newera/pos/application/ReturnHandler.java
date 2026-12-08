package com.newera.pos.application;

import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.QuantitiesResult;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.application.interfaces.TransactionResult;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Return;
import com.newera.pos.domain.transactions.ReturnLineItem;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.domain.transactions.SaleLineItem;
import com.newera.pos.domain.transactions.Transaction;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * ReturnHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class ReturnHandler {

    private final CashierSession session;
    private final TransactionRepository transactions;
    private final StoreDatabaseSync sync;
    private final Clock clock;
    private final PaymentMethods paymentMethods;
    private final ReceiptPrinter printer;
    private Return ret;

    public ReturnHandler(CashierSession session, TransactionRepository transactions, StoreDatabaseSync sync,
                         Clock clock, PaymentMethods paymentMethods, ReceiptPrinter printer) {
        this.session = session;
        this.transactions = transactions;
        this.sync = sync;
        this.clock = clock;
        this.paymentMethods = paymentMethods;
        this.printer = printer;
    }

    /** Contract 5: a new return of this session; nothing is saved before it is confirmed. */
    public String makeNewReturn() {
        if (!session.isOpen()) {
            throw new IllegalStateException("A return can only be made inside an open cashier session (FR-20)");
        }
        String id = transactions.nextTransactionID();
        ret = session.createReturn(id);
        return id;
    }

    /**
     * Contract 6: the sale is read from the local copy first, then from the store database (FR-21). It must be a
     * sale within the refund period (BR-07). The quantities already returned come from this register and from the
     * other registers; when the store database does not answer the return is refused (review #70 E-2).
     */
    public SaleView findSale(String receiptNumber) {
        requireReturn();
        Sale sale;
        Optional<Transaction> local = transactions.find(receiptNumber);
        if (local.isPresent()) {
            sale = local.get() instanceof Sale s ? s : null;
        } else {
            TransactionResult remote = sync.findTransaction(receiptNumber);
            if (remote.status() == TransactionResult.Status.NOT_AVAILABLE) {
                return SaleView.rejected(SaleView.Status.SALE_NOT_AVAILABLE);
            }
            sale = remote.status() == TransactionResult.Status.FOUND && remote.transaction() instanceof Sale s ? s : null;
        }
        if (sale == null) {
            return SaleView.rejected(SaleView.Status.NOT_FOUND);
        }
        if (!sale.isWithinRefundPeriod(LocalDate.now(clock))) {
            return SaleView.rejected(SaleView.Status.TOO_OLD);
        }
        Map<Integer, Integer> atThisRegister = transactions.returnedQuantities(receiptNumber);
        QuantitiesResult atOthers = sync.returnedQuantities(receiptNumber);
        if (atOthers.status() == QuantitiesResult.Status.NOT_AVAILABLE) {
            return SaleView.rejected(SaleView.Status.SALE_NOT_AVAILABLE);
        }
        Map<Integer, Integer> returned = new HashMap<>();
        List<SaleView.Line> lines = new ArrayList<>();
        for (SaleLineItem l : sale.lines()) {
            int n = l.getLineNumber();
            int already = Math.max(atThisRegister.getOrDefault(n, 0), atOthers.returnedOf(n));
            returned.put(n, already);
            lines.add(new SaleView.Line(n, l.getProduct().getItemID(), l.getProduct().getName(), l.getQuantity(),
                    already));
        }
        ret.setSale(sale, returned);
        return SaleView.found(sale.getReceiptNumber(), tenderOf(sale.getPayment()), lines);
    }

    /** Contract 7: one return line, refunded at the price and tax paid in the sale (FR-22, FR-23). */
    public ReturnLineResult enterReturnItem(String itemID, int quantity, ItemCondition condition) {
        requireReturn();
        try {
            ReturnLineItem line = ret.addLineItem(itemID, quantity, condition);
            return ReturnLineResult.added(line.getLineNumber(), line.getSaleLine().getProduct().getName(), quantity,
                    condition, line.refundValue(), ret.refundTotal(), tenderOf(ret.originalPayment()));
        } catch (Return.LineRejected e) {
            return e.reason() == Return.Reason.NOT_IN_SALE
                    ? ReturnLineResult.notInSale()
                    : ReturnLineResult.quantityTooLarge(e.quantityLeft());
        }
    }

    /** Contract 37: the line is removed; answers the new refund total (FR-22). */
    public Money removeReturnItem(int lineNumber) {
        requireReturn();
        return ret.removeLineItem(lineNumber);
    }

    /**
     * Contract 8: the refund is paid by the payment method of the original tender (AD-08, BR-08): the handler never
     * tests the tender. A refund that needs a store manager (a card refund confirmed as failed, a check) pays nothing
     * and saves nothing. Otherwise the return is completed, saved in one database transaction with its Accounting
     * record, and the receipt is printed; a printer that fails does not undo the return (IR-13).
     */
    public ConfirmResult confirmReturn() {
        requireReturn();
        if (ret.lines().isEmpty()) {
            return ConfirmResult.noLines();
        }
        Money amount = ret.refundTotal();
        Payment original = ret.originalPayment();
        if (original == null) {
            throw new IllegalStateException("the original sale has no payment");
        }
        PaymentMethod method = paymentMethods.get(original.tender());
        RefundOutcome outcome = method.refund(original, amount, session.getCashier().getEmployeeID());
        ret.addRefund(outcome);
        if (!outcome.canBeSaved()) {
            return ConfirmResult.needsApproval(outcome.reason());
        }
        ret.setDateTime(clock.instant());
        AccountingRecord record = ret.complete();
        transactions.saveCompleted(ret, record);
        PrinterStatus printed = printer.print(ret.getReceipt());
        String receiptNumber = ret.getReceiptNumber();
        ret = null;
        return ConfirmResult.saved(outcome.state(), receiptNumber, printed, drawerStatusOf(outcome));
    }

    public RefundOutcome approveCashRefund(String managerID, String pin, String reason) {
        throw new UnsupportedOperationException("TODO: ReturnHandler.approveCashRefund");
    }

    public RefundOutcome checkRefundStatus() {
        throw new UnsupportedOperationException("TODO: ReturnHandler.checkRefundStatus");
    }

    /** Contract 36: the return and its lines are discarded; stock, sale and refund are not changed (FR-24). */
    public void cancelReturn() {
        requireReturn();
        if (ret.isComplete()) {
            throw new IllegalStateException("A confirmed return cannot be cancelled");
        }
        session.removeTransaction(ret);
        ret = null;
    }

    private void requireReturn() {
        if (ret == null) {
            throw new IllegalStateException("No return is active");
        }
    }

    private static DrawerStatus drawerStatusOf(RefundOutcome outcome) {
        if (outcome.drawerOpened() == null) {
            return null;
        }
        return outcome.drawerOpened() ? DrawerStatus.OPENED : DrawerStatus.ERROR;
    }

    /** The tender of the original payment, or null when the sale has no payment. */
    private static TenderType tenderOf(Payment payment) {
        return payment == null ? null : payment.tender();
    }
}
