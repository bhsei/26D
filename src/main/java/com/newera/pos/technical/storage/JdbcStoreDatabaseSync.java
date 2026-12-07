package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.Catalog;
import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.QuantitiesResult;
import com.newera.pos.application.interfaces.RentalConflict;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.SessionLookup;
import com.newera.pos.application.interfaces.SessionToReview;
import com.newera.pos.application.interfaces.StockDifference;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.application.interfaces.SyncResult;
import com.newera.pos.application.interfaces.TransactionResult;

/**
 * JdbcStoreDatabaseSync: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class JdbcStoreDatabaseSync implements StoreDatabaseSync {

    @Override
    public SyncResult copyMasterDataDown() {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.copyMasterDataDown");
    }

    @Override
    public SyncResult sendWaitingRecordsUp() {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.sendWaitingRecordsUp");
    }

    @Override
    public HoldResult putHold(String serialNumber, String transactionID) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.putHold");
    }

    @Override
    public void removeHold(String serialNumber, String transactionID) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.removeHold");
    }

    @Override
    public Page<ItemHold> listHolds(int limit, int offset) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.listHolds");
    }

    @Override
    public TransactionResult findTransaction(String transactionID) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.findTransaction");
    }

    @Override
    public CustomerResult findCustomer(String customerID) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.findCustomer");
    }

    @Override
    public QuantitiesResult returnedQuantities(String receiptNumber) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.returnedQuantities");
    }

    @Override
    public RentalsResult findOpenRentalsOfCustomer(String customerID) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.findOpenRentalsOfCustomer");
    }

    @Override
    public RentalResult findOpenRentalOfItem(String serialNumber) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.findOpenRentalOfItem");
    }

    @Override
    public SessionLookup findSessionToReview(String sessionID) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.findSessionToReview");
    }

    @Override
    public Page<StockDifference> listStockDifferences(int limit, int offset) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.listStockDifferences");
    }

    @Override
    public Page<SessionToReview> listSessionsToReview(int limit, int offset) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.listSessionsToReview");
    }

    @Override
    public StoreResult recordSessionReview(String sessionID, String managerID, String reason) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.recordSessionReview");
    }

    @Override
    public Page<RentalConflict> listRentalConflicts(int limit, int offset) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.listRentalConflicts");
    }

    @Override
    public StoreResult resolveRentalConflict(String conflictID, String managerID, String reason) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.resolveRentalConflict");
    }

    @Override
    public StoreResult changeSetting(String key, String value, String managerID) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.changeSetting");
    }

    @Override
    public StoreResult writeCatalog(Catalog catalog, CatalogFileInfo file, String managerID) {
        throw new UnsupportedOperationException("TODO: JdbcStoreDatabaseSync.writeCatalog");
    }
}
