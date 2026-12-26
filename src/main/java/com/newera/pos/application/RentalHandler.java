package com.newera.pos.application;

import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.payments.PayCheck;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Customer;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.LineTerms;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalData;
import com.newera.pos.domain.transactions.RentalLineItem;
import com.newera.pos.domain.transactions.RentalTotals;
import com.newera.pos.domain.transactions.TaxLine;
import com.newera.pos.domain.transactions.TaxRequest;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * RentalHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * UC3 Process Rental, contracts 10 to 15 and cancelRental (dsd_uc3_*.puml). One handler per use case (AD-01):
 * it uses the domain and the interfaces of application.interfaces, never the technical layer.
 */
public class RentalHandler {

    private final CashierSession session;
    private final TransactionRepository transactions;
    private final ItemRepository items;
    private final StoreDatabaseSync sync;
    private final TaxCalculator taxCalculator;
    private final SettingsRepository settings;
    private final PaymentMethods paymentMethods;
    private final ReceiptPrinter printer;
    private final Clock clock;
    private Rental rental;
    private PaymentMethod waitingMethod;

    public RentalHandler(CashierSession session, TransactionRepository transactions, ItemRepository items,
                         StoreDatabaseSync sync, TaxCalculator taxCalculator, SettingsRepository settings,
                         PaymentMethods paymentMethods, ReceiptPrinter printer, Clock clock) {
        this.session = session;
        this.transactions = transactions;
        this.items = items;
        this.sync = sync;
        this.taxCalculator = taxCalculator;
        this.settings = settings;
        this.paymentMethods = paymentMethods;
        this.printer = printer;
        this.clock = clock;
    }

    /** The rental in progress, if there is one (for the controller and the tests). */
    public Optional<Rental> currentRental() {
        return Optional.ofNullable(rental);
    }

    /**
     * Contract 10: a new rental of this session; nothing is saved before the payment. A rental that was left without paying
     * it (the cashier went back from S-08) is cancelled with its holds as in contract 34, so it does not block the register
     * (D-9).
     */
    public String makeNewRental() {
        if (!session.isOpen()) {
            throw new IllegalStateException("a rental can only be made inside an open cashier session");
        }
        if (rental != null) {
            cancelRental();
        }
        String id = transactions.nextTransactionID();
        rental = session.createRental(id, clock.instant());
        return id;
    }

    /**
     * Contract 11 (steps 4, 4a, 5a): the customer must be known, from the local copy or the store database,
     * and must have no overdue open rental (BR-12). When the store database is not available only the rentals
     * of this register are checked; the store accepts the risk (SRS 5.3 Q5).
     */
    public CustomerResult enterCustomerID(String customerID) {
        requireRental();
        Optional<Customer> local = transactions.findCustomer(customerID);
        Customer customer;
        if (local.isPresent()) {
            customer = local.get();
        } else {
            CustomerResult remote = sync.findCustomer(customerID);
            if (remote.status() != CustomerResult.Status.FOUND) {
                return CustomerResult.notFound();
            }
            customer = remote.customer();
        }
        LocalDate today = LocalDate.now(clock);
        List<Rental> open = new ArrayList<>(transactions.findOpenRentalsOfCustomer(customerID));
        RentalsResult atOthers = sync.findOpenRentalsOfCustomer(customerID);
        open.addAll(atOthers.rentals());
        for (Rental r : open) {
            if (r.hasOverdueLine(today)) {
                return CustomerResult.overdue(customer);
            }
        }
        rental.setCustomer(customer);
        return CustomerResult.found(customer);
    }

    /** Contract 12 (4a.3): a new customer gets the next customer ID; a new customer has no history. */
    public String registerCustomer() {
        requireRental();
        String customerID = transactions.nextCustomerID();
        rental.registerNewCustomer(customerID);
        return customerID;
    }

    /** Contract 13: the item must be Available (BR-11) and is put on hold for this rental. */
    public RentalLineResult enterRentalItem(String serialNumber) {
        requireRental();
        if (rental.hasItem(serialNumber)) {
            return RentalLineResult.rejected(RentalLineResult.Status.ALREADY_IN_RENTAL, null);
        }
        Optional<Item> found = items.findItem(serialNumber);
        if (found.isEmpty()) {
            return RentalLineResult.rejected(RentalLineResult.Status.UNKNOWN_ITEM, null);
        }
        Item item = found.get();
        if (item.status() != ItemStatus.AVAILABLE) {
            return RentalLineResult.rejected(RentalLineResult.Status.ITEM_NOT_AVAILABLE, item.status());
        }
        HoldResult hold = sync.putHold(serialNumber, rental.transactionID());
        if (hold == HoldResult.HELD_BY_OTHER) {
            return RentalLineResult.rejected(RentalLineResult.Status.ITEM_NOT_AVAILABLE, ItemStatus.AVAILABLE);
        }
        if (hold == HoldResult.NOT_AVAILABLE) {
            // rent from the local copy; a conflict is found later (AD-05)
            items.addLocalHold(serialNumber, rental.transactionID());
        }
        rental.addLine(item);
        RentalData data = item.description().rentalData();
        return RentalLineResult.added(rental.lines().size(), data.name(), item.status(),
                data.feePerDay(), data.deposit());
    }

    /** Contract 14 (also 8a, another period): 1, 3 or 7 days (BR-15). */
    public RentalLineResult selectRentalPeriod(int lineNumber, int days) {
        requireRental();
        LineTerms terms = rental.setPeriod(lineNumber, days);
        if (!terms.valid()) {
            return RentalLineResult.rejected(RentalLineResult.Status.INVALID_PERIOD, null);
        }
        return RentalLineResult.periodSet(lineNumber, terms.rentalFee(), terms.dueDate(), terms.deposit());
    }

    /** Contract 15: tax of the rental fees (not of the deposit, BR-10); default tax rate when the calculator is down. */
    public RentalTotals endRental() {
        requireRental();
        List<TaxLine> taxLines = rental.taxLines();
        List<TaxRequest.Line> lines = new ArrayList<>();
        for (TaxLine l : taxLines) {
            lines.add(new TaxRequest.Line(l.itemID(), 1, l.rentalFee()));
        }
        TaxResult result = taxCalculator.calculateTax(new TaxRequest(rental.transactionID(),
                TaxRequest.Type.RENTAL, LocalDate.now(clock), lines));
        if (result.isOk()) {
            rental.setTax(result.taxPerLine());
        } else {
            rental.applyDefaultTaxRate(settings.current().defaultTaxRate());
        }
        return rental.complete();
    }

    /**
     * Contract 4 for a rental (dsd_uc3_pay_rental): the total includes the deposit; one tender per rental (BR-18).
     * APPROVED: the items become Rented, the rental and its Accounting record are saved in one database transaction
     * and the receipt is printed. After DECLINED, NOT_AVAILABLE or CARD_NOT_READ nothing is saved and the rental
     * stays open. When a card got no answer and the cashier chooses another tender, giveUp voids the card first.
     */
    public PaymentOutcome makePayment(Money amount, TenderType tender) {
        requireRental();
        PayCheck check = rental.canBePaid(amount, tender);
        if (check != PayCheck.OK) {
            return PaymentOutcome.refused(check);
        }
        PaymentMethod method = paymentMethods.get(tender);
        if (waitingMethod != null && waitingMethod != method) {
            waitingMethod.giveUp(rental);
            waitingMethod = null;
        }
        PaymentOutcome outcome = method.pay(rental, amount);
        if (outcome.status() == PaymentOutcome.Status.NOT_AVAILABLE) {
            waitingMethod = method;
        }
        if (!outcome.isApproved()) {
            return outcome;
        }
        waitingMethod = null;
        rental.setItemsRented();
        AccountingRecord record = rental.createAccountingRecord();
        transactions.saveCompleted(rental, record);
        Receipt receipt = rental.getReceipt();
        PrinterStatus printed = printer.print(receipt);
        String receiptNumber = rental.getReceiptNumber();
        rental = null;
        return outcome.withReceipt(receiptNumber, printed);
    }

    /**
     * Cancels the rental: the holds are removed and the rental is dropped; it was never saved and the item
     * status does not change (FR-36). A card payment that got no answer is voided first (giveUp, IR-15).
     */
    public void cancelRental() {
        requireRental();
        if (rental.isPaid()) {
            throw new IllegalStateException("The rental " + rental.transactionID() + " is already paid");
        }
        if (waitingMethod != null) {
            waitingMethod.giveUp(rental);
            waitingMethod = null;
        }
        for (RentalLineItem line : rental.lines()) {
            String serial = line.item().getSerialNumber();
            sync.removeHold(serial, rental.transactionID());
            items.removeLocalHold(serial);
        }
        session.removeTransaction(rental);
        rental = null;
    }

    private void requireRental() {
        if (rental == null) {
            throw new IllegalStateException("There is no rental in progress");
        }
    }
}
