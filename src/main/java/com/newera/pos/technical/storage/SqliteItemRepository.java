package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.FlaggedProduct;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.LocalHold;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * SqliteItemRepository: products, items and local holds in the local database (design class diagram, diagram 3b;
 * tables {@code product}, {@code item}, {@code local_hold}). Only active products and items are found. The stock level
 * and the item status are changed by {@code TransactionRepository.saveCompleted}, in the same database transaction as
 * the transaction (AD-05).
 */
public class SqliteItemRepository implements ItemRepository {

    private static final String PRODUCT_COLUMNS =
            "p.item_id, p.name, p.price_cents, p.stock_level, p.reorder_threshold, p.is_rentable, "
                    + "p.rental_fee_per_day_cents, p.deposit_cents";

    private final SqliteDatabase db;

    public SqliteItemRepository(SqliteDatabase db) {
        this.db = db;
    }

    @Override
    public Optional<ProductDescription> findProduct(String itemID) {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT " + PRODUCT_COLUMNS + " FROM product p WHERE p.item_id = ? AND p.is_active = 1",
                SqliteItemRepository::product, itemID).stream().findFirst());
    }

    @Override
    public Optional<Item> findItem(String serialNumber) {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT i.serial_number, i.status, " + PRODUCT_COLUMNS
                        + " FROM item i JOIN product p ON p.item_id = i.item_id"
                        + " WHERE i.serial_number = ? AND i.is_active = 1 AND p.is_active = 1",
                r -> new Item(r.getString("serial_number"), ItemStatus.valueOf(r.getString("status")), product(r)),
                serialNumber).stream().findFirst());
    }

    @Override
    public List<FlaggedProduct> listBelowThreshold(int limit, int offset) {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT item_id, name, stock_level, reorder_threshold FROM product"
                        + " WHERE is_active = 1 AND stock_level < reorder_threshold ORDER BY item_id LIMIT ? OFFSET ?",
                r -> new FlaggedProduct(r.getString("item_id"), r.getString("name"), r.getInt("stock_level"),
                        r.getInt("reorder_threshold")),
                limit, offset));
    }

    @Override
    public void addLocalHold(String serialNumber, String transactionID) {
        db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT OR REPLACE INTO local_hold (serial_number, transaction_id, held_since) VALUES (?, ?, ?)",
                serialNumber, transactionID, Instant.now()));
    }

    @Override
    public void removeLocalHold(String serialNumber) {
        db.inTransaction(c -> SqliteDatabase.update(c, "DELETE FROM local_hold WHERE serial_number = ?", serialNumber));
    }

    @Override
    public List<LocalHold> localHolds() {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT serial_number, transaction_id, held_since FROM local_hold ORDER BY held_since, serial_number",
                r -> new LocalHold(r.getString("serial_number"), r.getString("transaction_id"),
                        SqliteDatabase.instant(r, "held_since"))));
    }

    private static ProductDescription product(ResultSet r) throws SQLException {
        return new ProductDescription(r.getString("item_id"), r.getString("name"), SqliteDatabase.money(r, "price_cents"),
                r.getInt("stock_level"), r.getInt("reorder_threshold"), r.getInt("is_rentable") == 1,
                SqliteDatabase.money(r, "rental_fee_per_day_cents"), SqliteDatabase.money(r, "deposit_cents"));
    }
}
