package com.newera.pos.application;

import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.application.interfaces.RefundRecord;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.application.interfaces.TransactionResult;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.Refund;
import com.newera.pos.domain.payments.RefundData;
import com.newera.pos.domain.payments.RefundOutcome;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Customer;
import com.newera.pos.domain.transactions.OpenLineResult;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalLineItem;
import com.newera.pos.domain.transactions.RentalReturn;
import com.newera.pos.domain.transactions.Transaction;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * RentalReturnHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Use-case controller of UC5 Return Rental (dsd_uc5_*.puml): contracts 22, 23, 26, 27, 28 and 35 in W13; the
 * extensions 5b (findRentalsOfCustomer, selectRental), 7b (makePayment), 9b2a/9c (approveCashRefund) and 9b2b
 * (checkRefundStatus) in W14. A request that is not allowed in the current state throws
 * IllegalStateException (409); a wrong value throws IllegalArgumentException (400).
 */
public class RentalReturnHandler {

    /** A receipt number is the register ID and a counter of 6 digits (R01-000123); any other code is a serial number. */
    private static final Pattern RECEIPT_NUMBER = Pattern.compile("^[A-Za-z0-9]+-\\d{6}$");

    private CashierSession session;
    private RentalReturn rentalReturn;
    private final TransactionRepository transactions;
    private final StoreDatabaseSync sync;
    private final TaxCalculator taxCalculator;
    private final SettingsRepository settings;
    private final PaymentMethods paymentMethods;
    private final ReceiptPrinter printer;
    private final ManagerApproval approval;
    private final PaymentService payment;
    private final Clock clock;
    private PaymentMethod waitingMethod;

    public RentalReturnHandler(CashierSession session, TransactionRepository transactions, StoreDatabaseSync sync,
                               TaxCalculator taxCalculator, SettingsRepository settings, PaymentMethods paymentMethods,
                               ReceiptPrinter printer, ManagerApproval approval, PaymentService payment, Clock clock) {
        this.session = session;
        this.transactions = transactions;
        this.sync = sync;
        this.taxCalculator = taxCalculator;
        this.settings = settings;
        this.paymentMethods = paymentMethods;
        this.printer = printer;
        this.approval = approval;
        this.payment = payment;
        this.clock = clock;
    }

    /** The rental return in progress, if there is one (for the controller and the tests). */
    public Optional<RentalReturn> currentRentalReturn() {
        return Optional.ofNullable(rentalReturn);
    }

    /**
     * Contract 22: a new rental return of the open session; nothing is saved before it is confirmed. One that was left
     * without confirming it (S-09 was reloaded or closed) is cancelled as in contract 35, so it does not block the screen
     * nor the closing of the session (D-9). It is a 409 when its amount due is already paid.
     */
    public String makeNewRentalReturn() {
        if (!session.isOpen()) {
            throw new IllegalStateException("a rental return can only be made inside an open cashier session");
        }
        if (rentalReturn != null) {
            cancelRentalReturn();
        }
        String id = transactions.nextTransactionID();
        rentalReturn = session.createRentalReturn(id, clock.instant());
        return id;
    }

    /**
     * Contract 23: the code is a rental receipt number or the serial number of a rented item. The local database is
     * asked first; a rental of another register comes from the store database (AD-05).
     */
    public FindRentalResult findRental(String code) {
        requireRentalReturn();
        if (rentalReturn.getRentalLine() != null) {
            throw new IllegalStateException("the rental of this rental return is already found");
        }
        Optional<Rental> rental;
        if (RECEIPT_NUMBER.matcher(code).matches()) {
            Optional<Transaction> found = transactions.find(code);
            if (found.isEmpty()) {
                TransactionResult remote = sync.findTransaction(code);
                if (remote.status() == TransactionResult.Status.NOT_AVAILABLE) {
                    return FindRentalResult.of(FindRentalResult.Status.RENTAL_NOT_AVAILABLE);
                }
                if (remote.status() == TransactionResult.Status.FOUND) {
                    found = Optional.ofNullable(remote.transaction());
                }
            }
            // a sale or a return has the same answer as 5a
            rental = found.filter(Rental.class::isInstance).map(Rental.class::cast);
        } else {
            rental = transactions.findOpenRentalOfItem(code);
            if (rental.isEmpty()) {
                RentalResult remote = sync.findOpenRentalOfItem(code);
                if (remote.status() == RentalResult.Status.NOT_AVAILABLE) {
                    return FindRentalResult.of(FindRentalResult.Status.RENTAL_NOT_AVAILABLE);
                }
                if (remote.status() == RentalResult.Status.FOUND) {
                    rental = Optional.ofNullable(remote.rental());
                }
            }
        }
        if (rental.isEmpty()) {
            return FindRentalResult.of(FindRentalResult.Status.NO_OPEN_RENTAL);
        }
        OpenLineResult open = rental.get().openLineFor(code);
        return switch (open.kind()) {
            case NONE -> FindRentalResult.of(FindRentalResult.Status.NO_OPEN_RENTAL);
            case SEVERAL -> FindRentalResult.of(FindRentalResult.Status.SERIAL_NUMBER_NEEDED);
            case LINE -> FindRentalResult.found(rentalReturn.setRentalLine(rental.get(), open.line()));
        };
    }

    /**
     * Contract 24 (5b): the open rentals of the customer, when there is neither a receipt nor a readable serial number.
     * The rentals of this register come from the local database and those of the other registers from the answer of
     * the store database (no local copy, as in findRental); a rental already sent up is in both and is listed once
     * (dsd_uc5_find_rental).
     */
    public OpenRentalsResult findRentalsOfCustomer(String customerID) {
        requireRentalReturn();
        if (rentalReturn.getRentalLine() != null) {
            throw new IllegalStateException("the rental of this rental return is already found");
        }
        Optional<Customer> customer = transactions.findCustomer(customerID);
        if (customer.isEmpty()) {
            return OpenRentalsResult.customerNotFound();
        }
        RentalsResult remote = sync.findOpenRentalsOfCustomer(customerID);
        List<Rental> openRentals = new ArrayList<>(transactions.findOpenRentalsOfCustomer(customerID));
        for (Rental other : remote.rentals()) {
            boolean listed = openRentals.stream().anyMatch(r -> r.transactionID().equals(other.transactionID()));
            if (!listed) {
                openRentals.add(other);
            }
        }
        rentalReturn.setCustomer(customer.get(), openRentals);
        List<OpenRental> result = new ArrayList<>();
        for (Rental rental : openRentals) {
            List<RentalLineItem> open = rental.lines().stream().filter(l -> !l.isClosed()).toList();
            if (open.isEmpty()) {
                continue;
            }
            List<String> items = open.stream()
                    .map(l -> l.item().description().getName() + " " + l.item().getSerialNumber())
                    .toList();
            LocalDate firstDue = open.stream().map(RentalLineItem::dueDate).min(LocalDate::compareTo).orElseThrow();
            result.add(new OpenRental(rental.transactionID(), rental.rentalDate(), items, firstDue));
        }
        OpenRentalsResult.Status status = remote.status() == RentalsResult.Status.NOT_AVAILABLE
                ? OpenRentalsResult.Status.STORE_NOT_AVAILABLE : OpenRentalsResult.Status.FOUND;
        return OpenRentalsResult.of(status, result);
    }

    /** Contract 25 (5b): the cashier selects one of the open rentals of the customer; same answer as findRental. */
    public FindRentalResult selectRental(String rentalID) {
        requireRentalReturn();
        if (rentalReturn.getRentalLine() != null) {
            throw new IllegalStateException("the rental of this rental return is already found");
        }
        Optional<Rental> rental = rentalReturn.openRentalOfCustomer(rentalID);
        if (rental.isEmpty()) {
            return FindRentalResult.of(FindRentalResult.Status.RENTAL_NOT_OPEN);
        }
        OpenLineResult open = rental.get().openLine();
        return switch (open.kind()) {
            case NONE -> FindRentalResult.of(FindRentalResult.Status.RENTAL_NOT_OPEN);
            case SEVERAL -> FindRentalResult.of(FindRentalResult.Status.SERIAL_NUMBER_NEEDED);
            case LINE -> FindRentalResult.found(rentalReturn.setRentalLine(rental.get(), open.line()));
        };
    }

    /**
     * Contract 26: days late, late fee and its tax (Tax Calculator, or the default rate when it is not available,
     * 7a1); for an undamaged item the refund of the deposit or the amount still due (7b).
     */
    public ConditionResult recordCondition(ItemCondition condition, String damageNote) {
        requireRentalReturn();
        if (rentalReturn.getRentalLine() == null) {
            throw new IllegalStateException("the rental is not found yet");
        }
        LocalDate today = LocalDate.now(clock);
        Money lateFee = rentalReturn.recordCondition(condition, damageNote, today);
        if (rentalReturn.getDaysLate() > 0) {
            TaxResult tax = taxCalculator.calculateTax(rentalReturn.toTaxRequest());
            if (tax.isOk()) {
                rentalReturn.setLateFeeTax(sumOf(tax), false);
            } else {
                rentalReturn.applyDefaultTaxRate(settings.current().defaultTaxRate());
            }
        }
        if (condition == ItemCondition.DAMAGED) {
            // 6a.4: the late fee and its tax are only recorded; the refund is set by confirmDamage
            return new ConditionResult(ConditionResult.Status.DAMAGE_PENDING, rentalReturn.getDaysLate(), lateFee,
                    rentalReturn.getLateFeeTax(), null, null, rentalReturn.isTaxToBeCorrected());
        }
        RefundData refund = rentalReturn.calculateRefund();
        return new ConditionResult(ConditionResult.Status.CALCULATED, rentalReturn.getDaysLate(), lateFee,
                rentalReturn.getLateFeeTax(), refund.refundTotal(), refund.amountDue(), rentalReturn.isTaxToBeCorrected());
    }

    /** Contract 27: a store manager confirms the damage (FR-52); the PIN is not kept (NFR-08). */
    public DamageResult confirmDamage(String managerID, String pin) {
        requireRentalReturn();
        if (rentalReturn.getCondition() != ItemCondition.DAMAGED) {
            throw new IllegalStateException("the item is not recorded as damaged");
        }
        ApprovalResult check = approval.check(managerID, pin);
        if (check.status() != ApprovalResult.Status.OK) {
            return new DamageResult(DamageResult.Status.NOT_APPROVED, null);
        }
        rentalReturn.confirmDamage(check.manager());
        return new DamageResult(DamageResult.Status.CONFIRMED, rentalReturn.refundTotal());
    }

    /**
     * Contract 4 in 7b: the customer pays the amount still due (late fee and its tax above the deposit) with any
     * tender, through PaymentMethods as in UC1 (AD-08, BR-18). Nothing is saved here: the payment is saved with the
     * rental return by confirmRentalReturn (dsd_uc5_confirm_rental_return). A card payment without answer is voided
     * when the cashier gives it up (AD-07, IR-15).
     */
    public PaymentOutcome makePayment(Money amount, TenderType tender) {
        requireRentalReturn();
        PayCheck check = rentalReturn.canBePaid(amount, tender);
        if (check != PayCheck.OK) {
            return PaymentOutcome.refused(check);
        }
        PaymentMethod method = paymentMethods.get(tender);
        if (waitingMethod != null && waitingMethod != method) {
            waitingMethod.giveUp(rentalReturn);
            waitingMethod = null;
        }
        PaymentOutcome outcome = method.pay(rentalReturn, amount);
        if (outcome.status() == PaymentOutcome.Status.NOT_AVAILABLE) {
            waitingMethod = method;
        } else if (outcome.isApproved()) {
            waitingMethod = null;
        }
        return outcome;
    }

    /**
     * Contract 28: the deposit is refunded with the tender of the rental (AD-08: the handler never checks the tender),
     * then the rental return is completed and saved with its Accounting record in one database transaction, and the
     * receipt is printed. NEEDS_APPROVAL (card declined, or check): nothing is paid and nothing is saved yet.
     */
    public ConfirmResult confirmRentalReturn() {
        requireRentalReturn();
        if (rentalReturn.getCondition() == null) {
            throw new IllegalStateException("the condition of the item is not recorded yet");
        }
        Money amount = rentalReturn.refundTotal();
        RefundOutcome outcome = null;
        if (!amount.equals(Money.ZERO)) {
            Payment original = rentalReturn.rentalPayment();
            PaymentMethod method = paymentMethods.get(original.tender());
            outcome = method.refund(rentalReturn.transactionID(), original, amount, session.getCashier().getEmployeeID());
            rentalReturn.addRefund(outcome);
            if (!outcome.canBeSaved()) {
                return ConfirmResult.needsApproval(outcome.reason());
            }
        }
        AccountingRecord record = rentalReturn.complete();
        transactions.saveCompleted(rentalReturn, record);
        PrinterStatus printed = printer.print(rentalReturn.getReceipt());
        String receiptNumber = rentalReturn.getReceiptNumber();
        rentalReturn = null;
        return ConfirmResult.saved(outcome == null ? null : outcome.state(), receiptNumber, printed,
                drawerStatusOf(outcome));
    }

    /**
     * Contract 9 for UC5 (9b2a, 9c, dsd_uc2_approveCashRefund): a store manager approves a cash refund of a refund that
     * waits for approval. Before the save (card declined or check at confirmRentalReturn) the rental return is
     * completed and saved as in Contract 28, with the approval in its CASH_PAID row; after the save (a PENDING card
     * refund that then failed) only a new CASH_PAID row is added. The cash drawer opens in both cases (IR-14).
     * A refund that does not wait for approval throws IllegalStateException (409).
     */
    public ConfirmResult approveCashRefund(String rentalReturnID, String managerID, String pin, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("the approval of a cash refund needs a reason");
        }
        if (rentalReturn != null && rentalReturn.transactionID().equals(rentalReturnID)) {
            return approveBeforeTheSave(managerID, pin, reason);
        }
        RefundRecord saved = savedRefund(rentalReturnID);
        if (saved.state() != RefundState.NEEDS_APPROVAL) {
            throw new IllegalStateException("this refund does not need an approval");
        }
        ApprovalResult check = approval.check(managerID, pin);
        if (check.status() != ApprovalResult.Status.OK) {
            return ConfirmResult.notApproved();
        }
        RefundOutcome cash = paymentMethods.get(TenderType.CASH).refund(rentalReturnID, null, saved.amount(),
                session.getCashier().getEmployeeID());
        transactions.addRefundStatus(saved.refundID(), RefundState.CASH_PAID, null,
                check.manager().getEmployeeID(), reason);
        // the rental return and its receipt were saved before; a copy is printed with reprintReceipt (FR-29)
        return ConfirmResult.saved(RefundState.CASH_PAID, rentalReturnID, null, drawerStatusOf(cash));
    }

    private ConfirmResult approveBeforeTheSave(String managerID, String pin, String reason) {
        Refund refund = rentalReturn.getRefund();
        if (refund == null || refund.getState() != RefundState.NEEDS_APPROVAL) {
            throw new IllegalStateException("this refund does not need an approval");
        }
        ApprovalResult check = approval.check(managerID, pin);
        if (check.status() != ApprovalResult.Status.OK) {
            return ConfirmResult.notApproved();
        }
        refund.approve(check.manager(), reason);
        RefundOutcome cash = paymentMethods.get(TenderType.CASH).refund(rentalReturn.transactionID(), rentalReturn.rentalPayment(),
                refund.getAmount(), session.getCashier().getEmployeeID());
        AccountingRecord record = rentalReturn.complete();
        transactions.saveCompleted(rentalReturn, record);
        PrinterStatus printed = printer.print(rentalReturn.getReceipt());
        String receiptNumber = rentalReturn.getReceiptNumber();
        rentalReturn = null;
        return ConfirmResult.saved(RefundState.CASH_PAID, receiptNumber, printed, drawerStatusOf(cash));
    }

    /**
     * 9b2b (dsd_uc2_checkRefundStatus, §3.7): the Payment Service is asked again for a card refund that was saved as
     * PENDING, with the same transaction ID; only a confirmed result changes the state (a new row of refund_status).
     * An unknown or unfinished result stays PENDING and never leads to cash.
     */
    public RefundOutcome checkRefundStatus(String rentalReturnID) {
        RefundRecord saved = savedRefund(rentalReturnID);
        if (saved.state() != RefundState.PENDING) {
            return new RefundOutcome(saved.state(), saved.reference(), null, null);
        }
        PaymentResult answer = payment.refundStatus(rentalReturnID);
        return switch (answer.status()) {
            case APPROVED -> {
                transactions.addRefundStatus(saved.refundID(), RefundState.CARD_REFUNDED, answer.paymentReference());
                yield RefundOutcome.cardRefunded(answer.paymentReference());
            }
            case DECLINED -> {
                transactions.addRefundStatus(saved.refundID(), RefundState.NEEDS_APPROVAL, null);
                yield RefundOutcome.needsApproval(answer.reason());
            }
            default -> RefundOutcome.pending();
        };
    }

    /** The saved refund of a rental return with its current state (pending refund mode of S-09, §3.8); empty when none. */
    public Optional<RefundRecord> findRefund(String rentalReturnID) {
        return transactions.findRefund(rentalReturnID).filter(r -> "RENTAL_RETURN".equals(r.transactionType()));
    }

    /** The refund of a saved rental return; a rental return without a saved refund is not allowed (409). */
    private RefundRecord savedRefund(String rentalReturnID) {
        Optional<RefundRecord> saved = transactions.findRefund(rentalReturnID);
        if (saved.isEmpty() || !"RENTAL_RETURN".equals(saved.get().transactionType())) {
            throw new IllegalStateException("the rental return " + rentalReturnID + " has no saved refund");
        }
        return saved.get();
    }

    /** Contract 35: a rental return that is not confirmed is discarded; the rental and the item do not change. */
    public void cancelRentalReturn() {
        requireRentalReturn();
        if (rentalReturn.getPayment() != null) {
            throw new IllegalStateException("the amount due of this rental return is already paid");
        }
        if (waitingMethod != null) {
            waitingMethod.giveUp(rentalReturn);
            waitingMethod = null;
        }
        session.removeTransaction(rentalReturn);
        rentalReturn = null;
    }

    private void requireRentalReturn() {
        if (rentalReturn == null) {
            throw new IllegalStateException("there is no rental return in progress");
        }
    }

    private static Money sumOf(TaxResult tax) {
        Money sum = Money.ZERO;
        for (var line : tax.taxPerLine()) {
            sum = sum.plus(line.tax());
        }
        return sum;
    }

    private static DrawerStatus drawerStatusOf(RefundOutcome outcome) {
        if (outcome == null || outcome.drawerOpened() == null) {
            return null;
        }
        return outcome.drawerOpened() ? DrawerStatus.OPENED : DrawerStatus.ERROR;
    }
}
