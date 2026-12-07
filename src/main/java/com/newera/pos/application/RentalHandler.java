package com.newera.pos.application;

import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TaxCalculator;
import com.newera.pos.application.interfaces.TaxResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.transactions.Customer;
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
    private final Clock clock;
    private Rental rental;

    public RentalHandler(CashierSession session, TransactionRepository transactions, ItemRepository items,
                         StoreDatabaseSync sync, TaxCalculator taxCalculator, SettingsRepository settings,
                         Clock clock) {
        this.session = session;
        this.transactions = transactions;
        this.items = items;
        this.sync = sync;
        this.taxCalculator = taxCalculator;
        this.settings = settings;
        this.clock = clock;
    }

    /** Contract 10: a new rental of this session; nothing is saved before the payment. */
    public String makeNewRental() {
        String id = transactions.nextTransactionID();
        rental = session.createRental(id);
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

    /** Payment of the rental: not written yet, it needs PaymentMethods and Transaction.canBePaid (UC1 and payments). */
    public PaymentOutcome makePayment(Money amount, TenderType tender) {
        throw new UnsupportedOperationException("TODO: RentalHandler.makePayment");
    }

    /**
     * Cancels the rental: the holds are removed and the rental is dropped; it was never saved and the item
     * status does not change (FR-36). The voiding of an unknown card payment (giveUp) comes with the payment.
     */
    public void cancelRental() {
        requireRental();
        for (RentalLineItem line : rental.lines()) {
            String serial = line.item().getSerialNumber();
            sync.removeHold(serial, rental.transactionID());
            items.removeLocalHold(serial);
        }
        rental = null;
    }

    private void requireRental() {
        if (rental == null) {
            throw new IllegalStateException("There is no rental in progress");
        }
    }
}
