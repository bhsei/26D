package com.newera.pos.application;

import com.newera.pos.application.interfaces.FlaggedProduct;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.RentalConflict;
import com.newera.pos.application.interfaces.SessionLookup;
import com.newera.pos.application.interfaces.SessionToReview;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

/**
 * ManagerHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Manager functions. Written so far: confirmSessionReview (UC4, Contract 29, Josué); the other bodies are
 * still to be written by their owners (the constructor then takes the collaborators they need).
 */
public class ManagerHandler {

    private final ManagerApproval approval;
    private final StoreDatabaseSync sync;

    public ManagerHandler(ManagerApproval approval, StoreDatabaseSync sync) {
        this.approval = approval;
        this.sync = sync;
    }

    public List<FlaggedProduct> listFlaggedProducts(String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.listFlaggedProducts");
    }

    public Page<RentalConflict> listRentalConflicts(String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.listRentalConflicts");
    }

    public StoreResult resolveRentalConflict(String conflictID, String managerID, String pin, String reason) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.resolveRentalConflict");
    }

    public void resendAccountingRecord(String transactionID, String managerID, String pin, String reason) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.resendAccountingRecord");
    }

    public Page<ItemHold> listHolds(String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.listHolds");
    }

    public StoreResult removeHold(String serialNumber, String managerID, String pin, String reason) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.removeHold");
    }

    public StoreResult changeDefaultTaxRate(BigDecimal rate, String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.changeDefaultTaxRate");
    }

    public void disableEmployee(String employeeID, String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.disableEmployee");
    }

    public void enableEmployee(String employeeID, String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.enableEmployee");
    }

    public Page<SessionToReview> listSessionsToReview(String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.listSessionsToReview");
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

    public QueueStatus getAccountingQueueStatus(String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.getAccountingQueueStatus");
    }

    public StoreResult importCatalog(Path file, String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.importCatalog");
    }
}
