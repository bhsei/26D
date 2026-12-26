package com.newera.pos.application;

import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.domain.transactions.SaleLineItem;
import com.newera.pos.domain.transactions.TotalData;
import java.util.List;
import java.util.Optional;

/**
 * SaleHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Use-case controller of UC1 Process Sale: contracts 1 to 4 and 31 to 33 (dsd_uc1_*.puml). It uses the domain and the
 * interfaces of application.interfaces, never the technical layer (AD-01).
 * A request that is not allowed in the current state (no sale, sale ended, sale paid) throws IllegalStateException
 * (409); a wrong line number, quantity or price throws IllegalArgumentException (400 or 404).
 */
public class SaleHandler {

    private CashierSession session;
    private Sale sale;
    private final TransactionRepository transactions;
    private final ProductCatalog catalog;
    private final TaxCalculator taxCalculator;
    private final SettingsRepository settings;
    private final PaymentMethods paymentMethods;
    private final ReceiptPrinter printer;
    private final ManagerApproval approval;
    private PaymentMethod waitingMethod;

    public SaleHandler(CashierSession session, TransactionRepository transactions, ProductCatalog catalog,
                       TaxCalculator taxCalculator, SettingsRepository settings, PaymentMethods paymentMethods,
                       ReceiptPrinter printer, ManagerApproval approval) {
        this.session = session;
        this.transactions = transactions;
        this.catalog = catalog;
        this.taxCalculator = taxCalculator;
        this.settings = settings;
        this.paymentMethods = paymentMethods;
        this.printer = printer;
        this.approval = approval;
    }

    /** The sale in progress, if there is one (for the controller and the tests). */
    public Optional<Sale> currentSale() {
        return Optional.ofNullable(sale);
    }

    /**
     * Contract 1: a new sale of the open session; nothing is saved before the payment. A sale that was left without paying
     * it (the cashier went back from S-04) is cancelled as in contract 33, so it does not block the register (D-9).
     */
    public String makeNewSale() {
        if (sale != null) {
            cancelSale();
        }
        String id = transactions.nextTransactionID();
        sale = session.createSale(id);
        return id;
    }

    /** Contract 2: the item is added from the local catalog; 4a unknown item; 11c warning when the stock goes below 0. */
    public LineResult enterItem(String itemID, int quantity) {
        requireSale();
        if (quantity <= 0) {
            throw new IllegalArgumentException("the quantity must be a whole number larger than 0");
        }
        Optional<ProductDescription> found = catalog.getProduct(itemID);
        if (found.isEmpty()) {
            return LineResult.unknownItem();
        }
        ProductDescription pd = found.get();
        SaleLineItem line = sale.addLineItem(pd, quantity);
        boolean stockBelowZero = pd.getStockLevel() - quantity < 0;
        return LineResult.added(line.getLineNumber(), pd.getName(), line.getUnitPrice(), line.getSubtotal(),
                sale.getSubtotal(), stockBelowZero);
    }

    /** Contract 32: the line is removed; the new running subtotal is answered. */
    public Money removeItem(int lineNumber) {
        requireSale();
        return sale.removeLineItem(lineNumber);
    }

    /** Contract 31: a new price for one line, approved by a store manager (BR-04); the PIN is not kept (NFR-08). */
    public LineResult overridePrice(int lineNumber, Money newPrice, String managerID, String pin) {
        requireSale();
        if (sale.line(lineNumber).isEmpty()) {
            throw new IllegalArgumentException("the sale has no line " + lineNumber);
        }
        ApprovalResult check = approval.check(managerID, pin);
        if (check.status() != ApprovalResult.Status.OK) {
            return LineResult.notApproved();
        }
        SaleLineItem line = sale.overridePrice(lineNumber, newPrice, check.manager());
        return LineResult.priceChanged(lineNumber, line.getProduct().getName(), line.getUnitPrice(),
                line.getSubtotal(), sale.getSubtotal());
    }

    /** Contract 3: the tax comes from the Tax Calculator; 7a: when it is not available the default rate is used. */
    public TotalResult endSale() {
        requireSale();
        if (!sale.hasLines()) {
            return TotalResult.noLines();
        }
        TaxResult tax = taxCalculator.calculateTax(sale.toTaxRequest());
        if (tax.isOk()) {
            sale.setTax(tax.taxPerLine());
        } else {
            sale.applyDefaultTaxRate(settings.current().defaultTaxRate());
        }
        TotalData totals = sale.complete();
        return TotalResult.ok(totals.subtotal(), totals.tax(), totals.total(), totals.taxToBeCorrected());
    }

    /**
     * Contract 4: one payment per sale (BR-18). After an approved payment the stock is reduced, the sale, its payment
     * and its Accounting record are saved in one database transaction, and the receipt is printed (FR-13 to FR-16).
     * After DECLINED, NOT_AVAILABLE or CARD_NOT_READ nothing is saved and the sale stays open.
     */
    public PaymentOutcome makePayment(Money amount, TenderType tender) {
        requireSale();
        PayCheck check = sale.canBePaid(amount, tender);
        if (check != PayCheck.OK) {
            return PaymentOutcome.refused(check);
        }
        PaymentMethod method = paymentMethods.get(tender);
        if (waitingMethod != null && waitingMethod != method) {
            // the cashier gives up a payment that got no answer: void it first (AD-07, IR-15)
            waitingMethod.giveUp(sale);
            waitingMethod = null;
        }
        PaymentOutcome outcome = method.pay(sale, amount);
        if (outcome.status() == PaymentOutcome.Status.NOT_AVAILABLE) {
            waitingMethod = method;
        }
        if (!outcome.isApproved()) {
            return outcome;
        }
        waitingMethod = null;
        sale.reduceStock();
        AccountingRecord record = sale.createAccountingRecord();
        transactions.saveCompleted(sale, record);
        Receipt receipt = sale.getReceipt();
        PrinterStatus printed = printer.print(receipt);
        String receiptNumber = sale.getReceiptNumber();
        sale = null;
        return outcome.withReceipt(receiptNumber, printed);
    }

    /** Contract 33: a sale that is not paid is discarded; no stock change and no Accounting record. */
    public void cancelSale() {
        requireSale();
        if (sale.isPaid()) {
            throw new IllegalStateException("the sale " + sale.transactionID() + " is already paid");
        }
        if (waitingMethod != null) {
            waitingMethod.giveUp(sale);
            waitingMethod = null;
        }
        session.removeTransaction(sale);
        sale = null;
    }

    public List<TenderStatus> getAvailableTenders() {
        return paymentMethods.availableTenders();
    }

    private void requireSale() {
        if (sale == null) {
            throw new IllegalStateException("there is no sale in progress");
        }
    }
}
