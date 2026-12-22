package com.newera.pos.application.interfaces;

/**
 * StoreDatabaseSync: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface StoreDatabaseSync {

    SyncResult copyMasterDataDown();

    SyncResult sendWaitingRecordsUp();

    HoldResult putHold(String serialNumber, String transactionID);

    void removeHold(String serialNumber, String transactionID);

    Page<ItemHold> listHolds(int limit, int offset);

    TransactionResult findTransaction(String transactionID);

    CustomerResult findCustomer(String customerID);

    QuantitiesResult returnedQuantities(String receiptNumber);

    RentalsResult findOpenRentalsOfCustomer(String customerID);

    RentalResult findOpenRentalOfItem(String serialNumber);

    SessionLookup findSessionToReview(String sessionID);

    Page<StockDifference> listStockDifferences(int limit, int offset);

    Page<SessionToReview> listSessionsToReview(int limit, int offset);

    StoreResult recordSessionReview(String sessionID, String managerID, String reason);

    Page<RentalConflict> listRentalConflicts(int limit, int offset);

    ConflictResolution resolveRentalConflict(String conflictID, String managerID, String reason);

    StoreResult changeSetting(String key, String value, String managerID);

    StoreResult writeCatalog(Catalog catalog, CatalogFileInfo file, String managerID);
}
