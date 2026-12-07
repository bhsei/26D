package com.newera.pos.application;

import com.newera.pos.application.interfaces.FlaggedProduct;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.QueueStatus;
import com.newera.pos.application.interfaces.RentalConflict;
import com.newera.pos.application.interfaces.SessionToReview;
import com.newera.pos.application.interfaces.StoreResult;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

/**
 * ManagerHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class ManagerHandler {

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

    public ReviewResult confirmSessionReview(String sessionID, String managerID, String pin, String reason) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.confirmSessionReview");
    }

    public QueueStatus getAccountingQueueStatus(String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.getAccountingQueueStatus");
    }

    public StoreResult importCatalog(Path file, String managerID, String pin) {
        throw new UnsupportedOperationException("TODO: ManagerHandler.importCatalog");
    }
}
