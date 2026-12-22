package com.newera.pos.application;

import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.ConflictResolution;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.RefundRequest;
import com.newera.pos.application.interfaces.RentalConflict;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.SessionLookup;
import com.newera.pos.application.interfaces.SessionToReview;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.technical.logging.EventLog;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Optional;

/**
 * ManagerHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * The functions of the store manager (system_interfaces.md §3.6, FR-68 to FR-70, FR-74 to FR-76, IR-17). There is no
 * session of the store manager: every operation carries the manager ID and the PIN, which are checked like a login by
 * {@link ManagerApproval} (HR System, or the local list) and are never stored, logged or returned (NFR-08).
 *
 * <p>Order of the checks in every operation: the reason when the operation has one (400), the store manager and the PIN
 * (403, {@link NotApprovedException}), then the work. The store database is the master of the settings, the catalog, the
 * stock differences, the rental conflicts, the holds and the session reviews (AD-05): when it cannot be reached the
 * answer says so (409) and nothing changes.
 */
public class ManagerHandler {

    /** Largest page of a list (system_interfaces.md §2, "Lists"). */
    static final int MAX_LIMIT = 100;

    private final ManagerApproval approval;
    private final StoreDatabaseSync sync;
    private final ItemRepository items;
    private final EmployeeList employees;
    private final AccountingQueue queue;
    private final CatalogSource catalogSource;
    private final SettingsRepository settings;
    private final TransactionRepository transactions;
    private final PaymentService payment;
    private final EventLog log;

    public ManagerHandler(ManagerApproval approval, StoreDatabaseSync sync, ItemRepository items, EmployeeList employees,
                          AccountingQueue queue, CatalogSource catalogSource, SettingsRepository settings,
                          TransactionRepository transactions, PaymentService payment, EventLog log) {
        this.approval = approval;
        this.sync = sync;
        this.items = items;
        this.employees = employees;
        this.queue = queue;
        this.catalogSource = catalogSource;
        this.settings = settings;
        this.transactions = transactions;
        this.payment = payment;
        this.log = log;
    }

    /**
     * FR-68, FR-19, BR-09: the products below the reorder threshold, from the local copy (the stock level is an estimate
     * until the next synchronisation), and the products to check for stock, from the store database. When the store
     * database is not available only the first part is returned ({@code stockCheckAvailable} false).
     */
    public FlaggedProducts listFlaggedProducts(String managerID, String pin, int limit, int offset) {
        checkPage(limit, offset);
        approve(managerID, pin);
        return FlaggedProducts.of(items.listBelowThreshold(limit, offset), sync.listStockDifferences(limit, offset));
    }

    /** AD-05, BR-11: two rentals of the same item found after an offline register sent its transactions. */
    public Page<RentalConflict> listRentalConflicts(String managerID, String pin, int limit, int offset) {
        checkPage(limit, offset);
        approve(managerID, pin);
        return sync.listRentalConflicts(limit, offset);
    }

    /**
     * AD-05, QA-16: the rental that has the item is kept and the other one is closed with a full refund (the store
     * database writes the new rows, and the Accounting record waits in the queue of this register). The refund of a rental
     * paid by card is asked to the Payment Service. NOT_TO_REVIEW means that there is no unresolved conflict with this ID;
     * NOT_AVAILABLE that the store database cannot be reached.
     */
    public StoreResult resolveRentalConflict(String conflictID, String managerID, String pin, String reason) {
        requireReason(reason);
        String manager = approve(managerID, pin);
        ConflictResolution resolution = sync.resolveRentalConflict(conflictID, manager, reason);
        if (resolution.cardRefund() != null) {
            refundCard(resolution.cardRefund());
        }
        return resolution.status();
    }

    /**
     * IR-03, FR-55: the refund was saved as PENDING before the Payment Service is called, so it is never lost. Only a
     * confirmed refund changes the state. In any other case it stays PENDING and is listed in S-02 (FR-77): S-09 asks for
     * the result again and, when the card is refused, a store manager approves the refund in cash with the customer there.
     */
    private void refundCard(RefundRequest request) {
        PaymentResult answer = payment.refund(request);
        if (answer.status() == PaymentResult.Status.NOT_AVAILABLE) {
            answer = payment.refundStatus(request.transactionID());       // no answer: ask once with the same ID (IR-02)
        }
        if (answer.status() == PaymentResult.Status.APPROVED) {
            String refundID = transactions.findRefund(request.transactionID()).orElseThrow().refundID();
            transactions.addRefundStatus(refundID, RefundState.CARD_REFUNDED, answer.paymentReference());
        } else {
            log.logWarning("card refund of a rental conflict is pending", "transaction " + request.transactionID() + ", "
                    + answer.status());
        }
    }

    /**
     * AD-06, FR-76: the first record of the Accounting queue, refused by the Accounting System, is sent again after it was
     * corrected; the queue audits who did it, when and why. IllegalStateException (409) when the record is not the refused
     * first record.
     */
    public void resendAccountingRecord(String transactionID, String managerID, String pin, String reason) {
        requireReason(reason);
        String manager = approve(managerID, pin);
        queue.resend(transactionID, manager, reason);
    }

    /** AD-05: the items on hold in the store database, of all registers. */
    public Page<ItemHold> listHolds(String managerID, String pin, int limit, int offset) {
        checkPage(limit, offset);
        approve(managerID, pin);
        return sync.listHolds(limit, offset);
    }

    /**
     * AD-05: removes an old hold, for example after a register that crashed during a rental. A hold of an item that is
     * rented now is not removed (IllegalStateException, 409). NOT_AVAILABLE when the store database cannot be reached;
     * NOT_TO_REVIEW when the item has no hold. Who removed it and why goes to the EventLog.
     */
    public StoreResult removeHold(String serialNumber, String managerID, String pin, String reason) {
        requireReason(reason);
        String manager = approve(managerID, pin);
        Optional<ItemHold> hold = findHold(serialNumber);
        if (hold == null) {
            return StoreResult.NOT_AVAILABLE;
        }
        if (hold.isEmpty()) {
            return StoreResult.NOT_TO_REVIEW;
        }
        // findOpenRentalOfItem sees the open rentals of the other registers only, so a rental of this register is checked
        // with the item of the local copy (it is RENTED from the moment the rental is completed)
        if (items.findItem(serialNumber).map(item -> item.status() == ItemStatus.RENTED).orElse(false)) {
            throw new IllegalStateException("The item " + serialNumber + " is rented: its hold cannot be removed");
        }
        RentalResult open = sync.findOpenRentalOfItem(serialNumber);
        if (open.status() == RentalResult.Status.NOT_AVAILABLE) {
            return StoreResult.NOT_AVAILABLE;
        }
        if (open.status() == RentalResult.Status.FOUND) {
            throw new IllegalStateException("The item " + serialNumber + " is rented: its hold cannot be removed");
        }
        sync.removeHold(serialNumber, hold.get().transactionID());
        log.logWarning("hold removed by a store manager", "item " + serialNumber + ", transaction "
                + hold.get().transactionID() + ", manager " + manager + ", reason: " + reason);
        return StoreResult.OK;
    }

    /**
     * FR-69, IR-05: the default tax rate, as a fraction (0.0825 is 8.25 %), between 0 and 1. The store database is the
     * master of the settings (AD-05); the register gets the new rate with the next copy of the master data.
     */
    public StoreResult changeDefaultTaxRate(BigDecimal rate, String managerID, String pin) {
        if (rate == null || rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("The tax rate must be between 0 and 1");
        }
        String manager = approve(managerID, pin);
        return sync.changeSetting("default_tax_rate", rate.stripTrailingZeros().toPlainString(), manager);
    }

    /** FR-70, IR-09: the employee cannot log in at this register; the mark is kept after a refresh of the list. */
    public void disableEmployee(String employeeID, String managerID, String pin) {
        String manager = approve(managerID, pin);
        employees.setLocallyDisabled(employeeID, true, manager);
    }

    /** FR-70: the local mark is removed; the employee is active again. */
    public void enableEmployee(String employeeID, String managerID, String pin) {
        String manager = approve(managerID, pin);
        employees.setLocallyDisabled(employeeID, false, manager);
    }

    /** FR-74: the sessions of all registers with a cash difference larger than 5.00 that nobody has reviewed. */
    public Page<SessionToReview> listSessionsToReview(String managerID, String pin, int limit, int offset) {
        checkPage(limit, offset);
        approve(managerID, pin);
        return sync.listSessionsToReview(limit, offset);
    }

    /**
     * Contract 29 (DSD confirmSessionReview). The session lives in the store database (AD-05), so it is read and
     * updated through StoreDatabaseSync, the only class that talks to it.
     *
     * <p>Order of the checks: reason (400), store manager and PIN (403), the session (409 not available, 404 not found, 409 not to review), then the review
     * is written in one store database transaction that updates the session only if it is still to review.
     * The PIN is only given to ManagerApproval; it is not stored, logged or returned (NFR-08).
     */
    public ReviewResult confirmSessionReview(String sessionID, String managerID, String pin, String reason) {
        if (reason == null || reason.isBlank()) {
            return ReviewResult.INVALID_REASON;
        }
        ApprovalResult approved = approval.check(managerID, pin);
        if (approved.status() != ApprovalResult.Status.OK) {
            return ReviewResult.NOT_APPROVED;
        }
        SessionLookup lookup = sync.findSessionToReview(sessionID);
        if (lookup == SessionLookup.NOT_AVAILABLE) {
            return ReviewResult.STORE_NOT_AVAILABLE;
        }
        if (lookup == SessionLookup.NOT_FOUND) {
            return ReviewResult.NOT_FOUND;                       // a wrong session ID is not hidden as "not to review"
        }
        if (lookup == SessionLookup.NOT_TO_REVIEW) {
            return ReviewResult.NOT_TO_REVIEW;
        }
        // The write checks to_review again: a review from another register may have been faster.
        StoreResult written = sync.recordSessionReview(sessionID, approved.manager().getEmployeeID(), reason);
        return switch (written) {
            case OK -> ReviewResult.OK;
            case NOT_TO_REVIEW -> ReviewResult.NOT_TO_REVIEW;
            case NOT_AVAILABLE -> ReviewResult.STORE_NOT_AVAILABLE;
        };
    }

    /** FR-76, AD-06: number of records waiting, time of the oldest, and the first record when it was refused. */
    public QueueStatus getAccountingQueueStatus(String managerID, String pin) {
        approve(managerID, pin);
        return queue.status();
    }

    /**
     * IR-17: imports a catalog export file into the store database. Only a valid file is written; in every other case
     * the previous catalog is kept. The Catalog Source is asked with the name and date of the last import, so the same
     * file twice is NO_NEW_FILE.
     */
    public CatalogImportResult importCatalog(Path file, String managerID, String pin) {
        if (file == null) {
            throw new IllegalArgumentException("The file of the catalog is missing");
        }
        String manager = approve(managerID, pin);
        CatalogImport read = catalogSource.importCatalog(file, settings.current().lastCatalogFile());
        switch (read.status()) {
            case NO_NEW_FILE:
                return CatalogImportResult.of(CatalogImportResult.Status.NO_NEW_FILE);
            case REJECTED:
                return CatalogImportResult.of(CatalogImportResult.Status.REJECTED, read.reason());
            case NOT_AVAILABLE:
                return CatalogImportResult.of(CatalogImportResult.Status.FILE_NOT_AVAILABLE, read.reason());
            default:
                StoreResult written = sync.writeCatalog(read.catalog(), read.file(), manager);
                if (written == StoreResult.OK) {
                    return new CatalogImportResult(CatalogImportResult.Status.IMPORTED,
                            read.catalog().products().size(), null);
                }
                return CatalogImportResult.of(CatalogImportResult.Status.STORE_NOT_AVAILABLE);
        }
    }

    // ------------------------------------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------------------------------------

    /** The ID of the approved store manager; NotApprovedException when it is not one (403). */
    private String approve(String managerID, String pin) {
        ApprovalResult approved = approval.check(managerID, pin);
        if (approved.status() != ApprovalResult.Status.OK) {
            throw new NotApprovedException();
        }
        return approved.manager().getEmployeeID();
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("The reason is missing");
        }
    }

    private static void checkPage(int limit, int offset) {
        if (limit < 1 || limit > MAX_LIMIT || offset < 0) {
            throw new IllegalArgumentException("The limit must be between 1 and " + MAX_LIMIT + " and the offset 0 or more");
        }
    }

    /** The hold of an item, looking through the pages of the store database; null when it cannot be read. */
    private Optional<ItemHold> findHold(String serialNumber) {
        int offset = 0;
        while (true) {
            Page<ItemHold> page = sync.listHolds(MAX_LIMIT, offset);
            if (page.status() != Page.Status.OK) {
                return null;
            }
            for (ItemHold hold : page.items()) {
                if (hold.serialNumber().equals(serialNumber)) {
                    return Optional.of(hold);
                }
            }
            if (!page.hasMore()) {
                return Optional.empty();
            }
            offset += MAX_LIMIT;
        }
    }
}
