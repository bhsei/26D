package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.Catalog;
import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.ConflictResolution;
import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.ItemHold;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.QuantitiesResult;
import com.newera.pos.application.interfaces.RefundRequest;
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
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Customer;
import com.newera.pos.domain.transactions.Rental;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/**
 * JdbcStoreDatabaseSync: the only class that knows the store database (PostgreSQL, AD-05; design class diagram,
 * diagram 3b; tables of {@code db/store_schema.sql}).
 *
 * <p><b>Connection.</b> Every call opens a short connection and closes it ({@link #connectionTo}), so a broken
 * connection never lives on. When the store database cannot be reached, the calls answer NOT_AVAILABLE (the
 * register goes on with its local copy, AD-05). Only the first {@code SQLException} of the connection is a "not
 * available"; a refused record while sending is a FAILED {@link SyncResult}, which keeps the record in the list.
 *
 * <p><b>Down.</b> {@link #copyMasterDataDown} copies products, items, settings and customers, and the reviews of this
 * register's sessions, into the local database in one local database transaction. The stock level and the status of
 * the items of records that were not sent yet are corrected with those records, so a copy never undoes a sale or a
 * rental of the register that the store database does not know yet. The rentals of this register that were returned at
 * another register, or closed by a rental conflict, are closed in the local database too.
 *
 * <p><b>Up.</b> {@link #sendWaitingRecordsUp} sends the rows of {@code store_sync_list} in the order made, each one in
 * one store database transaction, and marks it as sent after the commit. A record that was committed but not marked
 * is sent again without harm: the transaction is inserted with {@code ON CONFLICT DO NOTHING}, and stock, items and
 * holds are changed only when the row was new. The stock level is changed by quantities; when it would go below zero
 * it becomes zero and the missing quantity is recorded in {@code stock_difference} (FR-19, FR-68). A rental of an
 * item that has another open rental is stored too, and a {@code sync_conflict} is recorded for the store manager
 * (BR-11). The {@code record_id} of a {@code HOLD_RELEASE} is {@code serialNumber|transactionID}.
 *
 * <p>The store manager functions answer NOT_AVAILABLE when the store database cannot be reached (409).
 */
public class JdbcStoreDatabaseSync implements StoreDatabaseSync {

    /** Opens a connection to the store database; a new one for every call. */
    @FunctionalInterface
    public interface ConnectionSource {
        Connection open() throws SQLException;
    }

    /** One piece of work in one store database transaction. */
    @FunctionalInterface
    private interface StoreWork<T> {
        T run(Connection c) throws SQLException;
    }

    /** A connection to the store database with a short time to connect and to wait for an answer. */
    public static ConnectionSource connectionTo(String url, String user, String password) {
        return () -> {
            Properties p = new Properties();
            p.setProperty("user", user);
            if (password != null) {
                p.setProperty("password", password);
            }
            p.setProperty("connectTimeout", "3");
            p.setProperty("loginTimeout", "3");
            p.setProperty("socketTimeout", "20");
            return DriverManager.getConnection(url, p);
        };
    }

    // Columns copied from the local database to the store database, with their type: s text, i int, l money or long,
    // b boolean, t timestamp, d date. The tables and columns are the same in both databases (data model v1.1).
    private static final String TRANSACTION_COLUMNS = "transaction_id:s,type:s,session_id:s,customer_id:s,created_at:t,subtotal_cents:l,"
            + "tax_cents:l,total_cents:l,is_complete:b,tax_to_correct:b,original_transaction_id:s,corrects_transaction_id:s";
    private static final String SALE_LINE_COLUMNS = "transaction_id:s,line_no:i,item_id:s,quantity:i,unit_price_cents:l,tax_cents:l,"
            + "price_overridden_by:s";
    private static final String RETURN_LINE_COLUMNS = "transaction_id:s,line_no:i,original_transaction_id:s,original_line_no:i,"
            + "quantity:i,condition:s,price_paid_cents:l,refund_cents:l,refund_tax_cents:l";
    private static final String RENTAL_LINE_COLUMNS = "transaction_id:s,line_no:i,serial_number:s,rental_period_days:i,"
            + "rental_fee_cents:l,fee_tax_cents:l,due_date:d,deposit_cents:l";
    private static final String RENTAL_RETURN_LINE_COLUMNS = "transaction_id:s,line_no:i,rental_transaction_id:s,rental_line_no:i,"
            + "returned_at:t,condition:s,damage_note:s,days_late:i,late_fee_cents:l,late_fee_tax_cents:l,amount_kept_cents:l,"
            + "amount_due_cents:l,refund_total_cents:l,confirmed_by:s";
    private static final String PAYMENT_COLUMNS = "payment_id:s,transaction_id:s,tender:s,amount_cents:l,paid_at:t,cash_tendered_cents:l,"
            + "change_due_cents:l,card_last4:s,authorization_code:s,payment_service_transaction_id:s,payment_reference:s";
    private static final String REFUND_COLUMNS = "refund_id:s,transaction_id:s,amount_cents:l,tender:s";
    private static final String REFUND_STATUS_COLUMNS = "refund_id:s,status_no:i,status:s,reference:s,changed_at:t,approved_by:s,"
            + "approval_reason:s";
    private static final String SESSION_COLUMNS = "session_id:s,register_id:s,employee_id:s,start_time:t,end_time:t,opening_cash_cents:l,"
            + "closing_cash_cents:l,difference_cents:l,to_review:b,is_interrupted:b,reviewed_by:s,reviewed_at:t,review_reason:s";

    private static final String PENDING_TRANSACTIONS =
            "(SELECT record_id FROM store_sync_list WHERE kind = 'TRANSACTION' AND sent_at IS NULL)";

    private final ConnectionSource store;
    private final SqliteDatabase local;
    private final String registerID;
    private final Object sendLock = new Object();
    private final Object copyLock = new Object();

    /**
     * @param store      how to connect to the store database
     * @param local      the local database of this register (the list of waiting records, the copy of the master data)
     * @param registerID the ID of this register, for example {@code R01}
     */
    public JdbcStoreDatabaseSync(ConnectionSource store, SqliteDatabase local, String registerID) {
        this.store = store;
        this.local = local;
        this.registerID = registerID;
    }

    // ------------------------------------------------------------------------------------------------------------
    // master data down
    // ------------------------------------------------------------------------------------------------------------

    @Override
    public SyncResult copyMasterDataDown() {
        synchronized (copyLock) {
            List<String> openHere = local.inTransaction(c -> SqliteDatabase.query(c, "SELECT DISTINCT l.transaction_id FROM rental_line l"
                    + " WHERE NOT EXISTS (SELECT 1 FROM rental_return_line rr WHERE rr.rental_transaction_id = l.transaction_id"
                    + " AND rr.rental_line_no = l.line_no)", r -> r.getString(1)));
            MasterData data;
            try {
                data = inStore(c -> readMasterData(c, openHere));
            } catch (SQLException e) {
                return SyncResult.notAvailable(e.getMessage());
            }
            int copied = local.inTransaction(c -> applyMasterData(c, data));
            return SyncResult.ok(copied);
        }
    }

    private record MasterData(List<Object[]> products, List<Object[]> items, List<Object[]> settings, List<String> customers,
                              List<Object[]> reviews, List<Object[]> returnedElsewhere) {
    }

    private MasterData readMasterData(Connection c, List<String> openHere) throws SQLException {
        return new MasterData(
                query(c, "SELECT item_id, name, price_cents, stock_level, reorder_threshold, is_rentable, rental_fee_per_day_cents,"
                        + " deposit_cents, is_active FROM product ORDER BY item_id",
                        r -> new Object[] {r.getString(1), r.getString(2), r.getLong(3), r.getInt(4), r.getInt(5), r.getBoolean(6),
                                nullableLong(r, 7), nullableLong(r, 8), r.getBoolean(9)}),
                query(c, "SELECT serial_number, item_id, status, is_active FROM item ORDER BY serial_number",
                        r -> new Object[] {r.getString(1), r.getString(2), r.getString(3), r.getBoolean(4)}),
                query(c, "SELECT setting_key, setting_value, updated_at FROM settings ORDER BY setting_key",
                        r -> new Object[] {r.getString(1), r.getString(2), SqliteDatabase.instant(r, "updated_at")}),
                query(c, "SELECT customer_id FROM customer ORDER BY customer_id", r -> r.getString(1)),
                query(c, "SELECT session_id, reviewed_by, reviewed_at, review_reason FROM cashier_session"
                        + " WHERE register_id = ? AND reviewed_at IS NOT NULL",
                        r -> new Object[] {r.getString(1), r.getString(2), SqliteDatabase.instant(r, "reviewed_at"), r.getString(4)},
                        registerID),
                query(c, "SELECT rr.transaction_id, t.created_at, t.subtotal_cents, t.tax_cents, t.total_cents, t.tax_to_correct, rr.line_no,"
                        + " rr.rental_transaction_id, rr.rental_line_no, rr.returned_at, rr.condition, rr.damage_note, rr.days_late,"
                        + " rr.late_fee_cents, rr.late_fee_tax_cents, rr.amount_kept_cents, rr.amount_due_cents, rr.refund_total_cents,"
                        + " rr.confirmed_by FROM rental_return_line rr JOIN pos_transaction t ON t.transaction_id = rr.transaction_id"
                        + " WHERE rr.rental_transaction_id = ANY (?) ORDER BY rr.transaction_id, rr.line_no",
                        r -> new Object[] {r.getString(1), SqliteDatabase.instant(r, "created_at"), r.getLong(3), r.getLong(4), r.getLong(5),
                                r.getBoolean(6), r.getInt(7), r.getString(8), r.getInt(9), SqliteDatabase.instant(r, "returned_at"),
                                r.getString(11), r.getString(12), r.getInt(13), r.getLong(14), r.getLong(15), r.getLong(16),
                                r.getLong(17), r.getLong(18), r.getString(19)},
                        c.createArrayOf("text", openHere.toArray())));
    }

    private int applyMasterData(Connection c, MasterData data) throws SQLException {
        // What the register did and the store database does not know yet: the stock level and the item status are corrected with it.
        Map<String, Integer> sold = new HashMap<>();
        SqliteDatabase.query(c, "SELECT item_id, SUM(quantity) FROM sale_line WHERE transaction_id IN " + PENDING_TRANSACTIONS
                + " GROUP BY item_id", r -> sold.put(r.getString(1), r.getInt(2)));
        Map<String, Integer> restocked = new HashMap<>();
        SqliteDatabase.query(c, "SELECT s.item_id, SUM(l.quantity) FROM return_line l JOIN sale_line s"
                + " ON s.transaction_id = l.original_transaction_id AND s.line_no = l.original_line_no WHERE l.transaction_id IN "
                + PENDING_TRANSACTIONS + " AND l.condition IN ('RESELLABLE','UNDAMAGED') GROUP BY s.item_id",
                r -> restocked.put(r.getString(1), r.getInt(2)));
        Set<String> rentedHere = new HashSet<>(SqliteDatabase.query(c, "SELECT serial_number FROM rental_line WHERE transaction_id IN "
                + PENDING_TRANSACTIONS, r -> r.getString(1)));

        int rows = 0;
        for (Object[] p : data.products()) {
            String itemID = (String) p[0];
            int stock = Math.max((Integer) p[3] - sold.getOrDefault(itemID, 0) + restocked.getOrDefault(itemID, 0), 0);
            SqliteDatabase.update(c,
                    "INSERT INTO product (item_id, name, price_cents, stock_level, reorder_threshold, is_rentable, rental_fee_per_day_cents,"
                            + " deposit_cents, is_active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (item_id) DO UPDATE SET"
                            + " name = excluded.name, price_cents = excluded.price_cents, stock_level = excluded.stock_level,"
                            + " reorder_threshold = excluded.reorder_threshold, is_rentable = excluded.is_rentable,"
                            + " rental_fee_per_day_cents = excluded.rental_fee_per_day_cents, deposit_cents = excluded.deposit_cents,"
                            + " is_active = excluded.is_active",
                    itemID, p[1], p[2], stock, p[4], p[5], p[6], p[7], p[8]);
            rows++;
        }
        for (Object[] i : data.items()) {
            String status = rentedHere.contains((String) i[0]) ? "RENTED" : (String) i[2];
            SqliteDatabase.update(c,
                    "INSERT INTO item (serial_number, item_id, status, is_active) VALUES (?, ?, ?, ?) ON CONFLICT (serial_number)"
                            + " DO UPDATE SET item_id = excluded.item_id, status = excluded.status, is_active = excluded.is_active",
                    i[0], i[1], status, i[3]);
            rows++;
        }
        for (Object[] s : data.settings()) {
            SqliteDatabase.update(c,
                    "INSERT INTO settings (setting_key, setting_value, updated_at) VALUES (?, ?, ?) ON CONFLICT (setting_key)"
                            + " DO UPDATE SET setting_value = excluded.setting_value, updated_at = excluded.updated_at",
                    s[0], s[1], s[2]);
            rows++;
        }
        for (String customerID : data.customers()) {
            rows += SqliteDatabase.update(c, "INSERT OR IGNORE INTO customer (customer_id) VALUES (?)", customerID);
        }
        for (Object[] review : data.reviews()) {
            rows += SqliteDatabase.update(c,
                    "UPDATE cashier_session SET to_review = 0, reviewed_by = ?, reviewed_at = ?, review_reason = ?"
                            + " WHERE session_id = ? AND reviewed_at IS NULL",
                    review[1], review[2], review[3], review[0]);
        }
        // The sessions of the other registers are not copied, so the copy of the rental return has the session of its rental.
        for (Object[] r : data.returnedElsewhere()) {
            SqliteDatabase.update(c, "INSERT OR IGNORE INTO pos_transaction (transaction_id, type, session_id, customer_id, created_at,"
                    + " subtotal_cents, tax_cents, total_cents, is_complete, tax_to_correct) SELECT ?, 'RENTAL_RETURN', session_id,"
                    + " customer_id, ?, ?, ?, ?, 1, ? FROM pos_transaction WHERE transaction_id = ?", r[0], r[1], r[2], r[3], r[4], r[5], r[7]);
            rows += SqliteDatabase.update(c, "INSERT OR IGNORE INTO rental_return_line (transaction_id, line_no, rental_transaction_id,"
                    + " rental_line_no, returned_at, condition, damage_note, days_late, late_fee_cents, late_fee_tax_cents,"
                    + " amount_kept_cents, amount_due_cents, refund_total_cents, confirmed_by)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    r[0], r[6], r[7], r[8], r[9], r[10], r[11], r[12], r[13], r[14], r[15], r[16], r[17], r[18]);
        }
        SqliteDatabase.update(c, "UPDATE register_state SET last_synced_at = ? WHERE register_id = ?", Instant.now(), registerID);
        return rows;
    }

    // ------------------------------------------------------------------------------------------------------------
    // records up
    // ------------------------------------------------------------------------------------------------------------

    @Override
    public SyncResult sendWaitingRecordsUp() {
        synchronized (sendLock) {
            int sent = 0;
            while (true) {
                Object[] next = local.inTransaction(c -> SqliteDatabase.query(c,
                        "SELECT seq, kind, record_id FROM store_sync_list WHERE sent_at IS NULL ORDER BY seq LIMIT 1",
                        r -> new Object[] {r.getLong(1), r.getString(2), r.getString(3)}).stream().findFirst().orElse(null));
                if (next == null) {
                    return SyncResult.ok(sent);
                }
                long seq = (Long) next[0];
                String kind = (String) next[1];
                String recordID = (String) next[2];
                try {
                    send(kind, recordID);
                } catch (SQLException e) {
                    if (isConnectionProblem(e)) {
                        return new SyncResult(SyncResult.Status.NOT_AVAILABLE, sent, e.getMessage());
                    }
                    return SyncResult.failed(sent, kind + " " + recordID + ": " + e.getMessage());
                } catch (IllegalStateException e) {
                    return SyncResult.failed(sent, kind + " " + recordID + ": " + e.getMessage());
                }
                local.inTransaction(c -> SqliteDatabase.update(c, "UPDATE store_sync_list SET sent_at = ? WHERE seq = ?", Instant.now(), seq));
                sent++;
            }
        }
    }

    private void send(String kind, String recordID) throws SQLException {
        switch (kind) {
            case "TRANSACTION" -> sendTransaction(recordID);
            case "SESSION" -> sendSession(recordID);
            case "REFUND_STATUS" -> sendRefundStatus(recordID);
            case "HOLD_RELEASE" -> {
                String[] parts = recordID.split("\\|", 2);
                inStore(c -> update(c, "DELETE FROM item_hold WHERE serial_number = ? AND transaction_id = ?", parts[0],
                        parts.length > 1 ? parts[1] : ""));
            }
            default -> throw new IllegalStateException("Unknown kind of record: " + kind);
        }
    }

    /** The rows of one table of the local database, as objects of the types of {@code columns}. */
    private List<Object[]> localRows(String table, String columns, String whereColumn, String value) {
        String[] spec = columns.split(",");
        StringBuilder names = new StringBuilder();
        for (String s : spec) {
            names.append(names.length() == 0 ? "" : ", ").append(s.split(":")[0]);
        }
        return local.inTransaction(c -> SqliteDatabase.query(c, "SELECT " + names + " FROM " + table + " WHERE " + whereColumn
                + " = ? ORDER BY " + (table.endsWith("_line") ? "line_no" : table.equals("refund_status") ? "status_no" : "1"),
                r -> {
                    Object[] row = new Object[spec.length];
                    for (int i = 0; i < spec.length; i++) {
                        row[i] = switch (spec[i].split(":")[1]) {
                            case "i" -> r.getObject(i + 1) == null ? null : r.getInt(i + 1);
                            case "l" -> nullableLong(r, i + 1);
                            case "b" -> r.getBoolean(i + 1);
                            case "t" -> SqliteDatabase.instant(r, spec[i].split(":")[0]);
                            case "d" -> r.getString(i + 1) == null ? null : LocalDate.parse(r.getString(i + 1));
                            default -> r.getString(i + 1);
                        };
                    }
                    return row;
                }, value));
    }

    /** Inserts rows read by {@link #localRows}; {@code onConflict} is the end of the statement. */
    private static int insertRows(Connection c, String table, String columns, List<Object[]> rows, String onConflict) throws SQLException {
        String[] spec = columns.split(",");
        StringBuilder names = new StringBuilder();
        StringBuilder marks = new StringBuilder();
        for (String s : spec) {
            names.append(names.length() == 0 ? "" : ", ").append(s.split(":")[0]);
            marks.append(marks.length() == 0 ? "?" : ", ?");
        }
        int inserted = 0;
        for (Object[] row : rows) {
            inserted += update(c, "INSERT INTO " + table + " (" + names + ") VALUES (" + marks + ") " + onConflict, row);
        }
        return inserted;
    }

    private void sendTransaction(String id) throws SQLException {
        List<Object[]> head = localRows("pos_transaction", TRANSACTION_COLUMNS, "transaction_id", id);
        if (head.isEmpty()) {
            throw new IllegalStateException("The transaction is not in the local database");
        }
        String type = (String) head.get(0)[1];
        List<Object[]> saleLines = List.of();
        List<Object[]> returnLines = List.of();
        List<Object[]> rentalLines = List.of();
        List<Object[]> rentalReturnLines = List.of();
        switch (type) {
            case "SALE" -> saleLines = localRows("sale_line", SALE_LINE_COLUMNS, "transaction_id", id);
            case "RETURN" -> returnLines = localRows("return_line", RETURN_LINE_COLUMNS, "transaction_id", id);
            case "RENTAL" -> rentalLines = localRows("rental_line", RENTAL_LINE_COLUMNS, "transaction_id", id);
            case "RENTAL_RETURN" -> rentalReturnLines = localRows("rental_return_line", RENTAL_RETURN_LINE_COLUMNS, "transaction_id", id);
            default -> throw new IllegalStateException("A " + type + " is not sent yet");
        }
        List<Object[]> payments = localRows("payment", PAYMENT_COLUMNS, "transaction_id", id);
        List<Object[]> refunds = localRows("refund", REFUND_COLUMNS, "transaction_id", id);
        List<Object[]> refundStatuses = refunds.isEmpty() ? List.of()
                : localRows("refund_status", REFUND_STATUS_COLUMNS, "refund_id", (String) refunds.get(0)[0]);
        String customerID = (String) head.get(0)[3];
        List<Object[]> sales = saleLines;
        List<Object[]> returns = returnLines;
        List<Object[]> rentals = rentalLines;
        List<Object[]> rentalReturns = rentalReturnLines;
        inStore(c -> {
            if (customerID != null) {
                update(c, "INSERT INTO customer (customer_id) VALUES (?) ON CONFLICT DO NOTHING", customerID);
            }
            if (insertRows(c, "pos_transaction", TRANSACTION_COLUMNS, head, "ON CONFLICT (transaction_id) DO NOTHING") == 0) {
                return null;                                      // already sent: nothing is changed twice
            }
            insertRows(c, "sale_line", SALE_LINE_COLUMNS, sales, "");
            insertRows(c, "return_line", RETURN_LINE_COLUMNS, returns, "");
            for (Object[] l : sales) {
                reduceStock(c, (String) l[2], (Integer) l[3], id);
            }
            for (Object[] l : returns) {
                if ("RESELLABLE".equals(l[5]) || "UNDAMAGED".equals(l[5])) {
                    update(c, "UPDATE product SET stock_level = stock_level + ? WHERE item_id = (SELECT item_id FROM sale_line"
                            + " WHERE transaction_id = ? AND line_no = ?)", l[4], l[2], l[3]);
                }
            }
            for (Object[] l : rentals) {
                rentItem(c, id, (Integer) l[1], (String) l[2], (Instant) head.get(0)[4]);
            }
            insertRows(c, "rental_line", RENTAL_LINE_COLUMNS, rentals, "");
            insertRows(c, "rental_return_line", RENTAL_RETURN_LINE_COLUMNS, rentalReturns, "");
            for (Object[] l : rentalReturns) {
                giveItemBack(c, (String) l[2], (Integer) l[3], (String) l[5]);
            }
            insertRows(c, "payment", PAYMENT_COLUMNS, payments, "");
            insertRows(c, "refund", REFUND_COLUMNS, refunds, "");
            insertRows(c, "refund_status", REFUND_STATUS_COLUMNS, refundStatuses, "");
            return null;
        });
    }

    /** Stock level down by the quantity; below zero it becomes zero and the missing quantity is recorded (FR-19, FR-68). */
    private void reduceStock(Connection c, String itemID, int quantity, String transactionID) throws SQLException {
        List<Integer> level = query(c, "SELECT stock_level FROM product WHERE item_id = ? FOR UPDATE", r -> r.getInt(1), itemID);
        if (level.isEmpty()) {
            throw new IllegalStateException("The product " + itemID + " is not in the store database");
        }
        int missing = Math.max(quantity - level.get(0), 0);
        update(c, "UPDATE product SET stock_level = ? WHERE item_id = ?", Math.max(level.get(0) - quantity, 0), itemID);
        if (missing > 0) {
            update(c, "INSERT INTO stock_difference (item_id, register_id, transaction_id, missing_quantity, recorded_at, is_checked)"
                    + " VALUES (?, ?, ?, ?, ?, FALSE)", itemID, registerID, transactionID, missing, Instant.now());
        }
    }

    /** The item is rented; the hold of the rental goes; a second open rental of the item is recorded as a conflict (BR-11). */
    private void rentItem(Connection c, String transactionID, int lineNo, String serialNumber, Instant created) throws SQLException {
        List<String> other = query(c,
                "SELECT l.transaction_id FROM rental_line l JOIN pos_transaction t ON t.transaction_id = l.transaction_id"
                        + " WHERE l.serial_number = ? AND l.transaction_id <> ? AND NOT EXISTS (SELECT 1 FROM rental_return_line rr"
                        + " WHERE rr.rental_transaction_id = l.transaction_id AND rr.rental_line_no = l.line_no)"
                        + " ORDER BY t.created_at, t.transaction_id LIMIT 1",
                r -> r.getString(1), serialNumber, transactionID);
        if (!other.isEmpty()) {
            update(c, "INSERT INTO sync_conflict (conflict_id, kind, serial_number, transaction_id, other_transaction_id, found_at,"
                    + " is_resolved) VALUES (?, 'DOUBLE_RENTAL', ?, ?, ?, ?, FALSE) ON CONFLICT DO NOTHING",
                    "C-" + transactionID + "-" + lineNo, serialNumber, transactionID, other.get(0), Instant.now());
        }
        update(c, "UPDATE item SET status = 'RENTED' WHERE serial_number = ?", serialNumber);
        update(c, "DELETE FROM item_hold WHERE serial_number = ? AND transaction_id = ?", serialNumber, transactionID);
    }

    /**
     * The item of a returned rental line is AVAILABLE, or UNDER_MAINTENANCE when it came back DAMAGED. It does not change when
     * another rental of the same item is still open (after a conflict the item is with that customer).
     */
    private static void giveItemBack(Connection c, String rentalID, int lineNo, String condition) throws SQLException {
        update(c, "UPDATE item SET status = ? WHERE serial_number = (SELECT serial_number FROM rental_line WHERE transaction_id = ?"
                + " AND line_no = ?) AND NOT EXISTS (SELECT 1 FROM rental_line o WHERE o.serial_number = item.serial_number"
                + " AND o.transaction_id <> ? AND NOT EXISTS (SELECT 1 FROM rental_return_line rr"
                + " WHERE rr.rental_transaction_id = o.transaction_id AND rr.rental_line_no = o.line_no))",
                "DAMAGED".equals(condition) ? "UNDER_MAINTENANCE" : "AVAILABLE", rentalID, lineNo, rentalID);
    }

    private void sendSession(String sessionID) throws SQLException {
        List<Object[]> rows = localRows("cashier_session", SESSION_COLUMNS, "session_id", sessionID);
        if (rows.isEmpty()) {
            throw new IllegalStateException("The session is not in the local database");
        }
        // the review is written in the store database only: a session that was reviewed there is never changed again
        inStore(c -> insertRows(c, "cashier_session", SESSION_COLUMNS, rows,
                "ON CONFLICT (session_id) DO UPDATE SET end_time = EXCLUDED.end_time, closing_cash_cents = EXCLUDED.closing_cash_cents,"
                        + " difference_cents = EXCLUDED.difference_cents, to_review = EXCLUDED.to_review,"
                        + " is_interrupted = EXCLUDED.is_interrupted WHERE cashier_session.reviewed_at IS NULL"));
    }

    private void sendRefundStatus(String refundID) throws SQLException {
        List<Object[]> rows = localRows("refund_status", REFUND_STATUS_COLUMNS, "refund_id", refundID);
        inStore(c -> insertRows(c, "refund_status", REFUND_STATUS_COLUMNS, rows, "ON CONFLICT (refund_id, status_no) DO NOTHING"));
    }

    // ------------------------------------------------------------------------------------------------------------
    // holds (UC3 step 7)
    // ------------------------------------------------------------------------------------------------------------

    /**
     * HELD: the hold is made (or it was made before for the same rental). HELD_BY_OTHER: the item cannot be held,
     * because another register holds it, or it is rented, under maintenance, not active or not in the store database.
     * NOT_AVAILABLE: the store database does not answer.
     */
    @Override
    public HoldResult putHold(String serialNumber, String transactionID) {
        try {
            return inStore(c -> {
                int made = update(c, "INSERT INTO item_hold (serial_number, register_id, transaction_id, held_since)"
                        + " SELECT ?, ?, ?, ? WHERE EXISTS (SELECT 1 FROM item WHERE serial_number = ? AND status = 'AVAILABLE'"
                        + " AND is_active) ON CONFLICT (serial_number) DO NOTHING",
                        serialNumber, registerID, transactionID, Instant.now(), serialNumber);
                if (made == 1) {
                    return HoldResult.HELD;
                }
                List<String[]> hold = query(c, "SELECT register_id, transaction_id FROM item_hold WHERE serial_number = ?",
                        r -> new String[] {r.getString(1), r.getString(2)}, serialNumber);
                boolean mine = !hold.isEmpty() && hold.get(0)[0].equals(registerID) && hold.get(0)[1].equals(transactionID);
                return mine ? HoldResult.HELD : HoldResult.HELD_BY_OTHER;
            });
        } catch (SQLException e) {
            return HoldResult.NOT_AVAILABLE;
        }
    }

    /** Removes the hold of the rental; when the store database is not available the removal waits in the list (it is sent later). */
    @Override
    public void removeHold(String serialNumber, String transactionID) {
        try {
            inStore(c -> update(c, "DELETE FROM item_hold WHERE serial_number = ? AND transaction_id = ?", serialNumber, transactionID));
        } catch (SQLException e) {
            local.inTransaction(c -> SqliteDatabase.update(c,
                    "INSERT INTO store_sync_list (kind, record_id, queued_at) VALUES ('HOLD_RELEASE', ?, ?)",
                    serialNumber + "|" + transactionID, Instant.now()));
        }
    }

    @Override
    public Page<ItemHold> listHolds(int limit, int offset) {
        return page("SELECT serial_number, register_id, transaction_id, held_since FROM item_hold ORDER BY held_since, serial_number",
                r -> new ItemHold(r.getString(1), r.getString(2), r.getString(3), SqliteDatabase.instant(r, "held_since")), limit, offset);
    }

    // ------------------------------------------------------------------------------------------------------------
    // transactions and customers of the other registers
    // ------------------------------------------------------------------------------------------------------------

    @Override
    public TransactionResult findTransaction(String transactionID) {
        try {
            return inStore(c -> TransactionReader.find(c, transactionID).map(TransactionResult::found)
                    .orElseGet(TransactionResult::notFound));
        } catch (SQLException e) {
            return TransactionResult.notAvailable();
        }
    }

    @Override
    public CustomerResult findCustomer(String customerID) {
        try {
            return inStore(c -> query(c, "SELECT customer_id FROM customer WHERE customer_id = ?", r -> new Customer(r.getString(1)),
                    customerID).stream().findFirst().map(CustomerResult::found).orElseGet(CustomerResult::notFound));
        } catch (SQLException e) {
            return CustomerResult.notAvailable();
        }
    }

    /** The quantities returned at the other registers; the returns of this register are in the local database. */
    @Override
    public QuantitiesResult returnedQuantities(String receiptNumber) {
        try {
            return QuantitiesResult.found(inStore(c -> TransactionReader.returnedQuantities(c, receiptNumber, registerID)));
        } catch (SQLException e) {
            return QuantitiesResult.notAvailable();
        }
    }

    @Override
    public RentalsResult findOpenRentalsOfCustomer(String customerID) {
        try {
            return RentalsResult.found(inStore(c -> TransactionReader.openRentalsOfCustomer(c, customerID, registerID)));
        } catch (SQLException e) {
            return RentalsResult.notAvailable();
        }
    }

    @Override
    public RentalResult findOpenRentalOfItem(String serialNumber) {
        try {
            Optional<Rental> rental = inStore(c -> TransactionReader.openRentalOfItem(c, serialNumber, registerID));
            return rental.map(RentalResult::found).orElseGet(RentalResult::notFound);
        } catch (SQLException e) {
            return RentalResult.notAvailable();
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // store manager functions
    // ------------------------------------------------------------------------------------------------------------

    @Override
    public SessionLookup findSessionToReview(String sessionID) {
        try {
            return inStore(c -> {
                List<Boolean> toReview = query(c, "SELECT to_review FROM cashier_session WHERE session_id = ?", r -> r.getBoolean(1),
                        sessionID);
                if (toReview.isEmpty()) {
                    return SessionLookup.NOT_FOUND;
                }
                return toReview.get(0) ? SessionLookup.TO_REVIEW : SessionLookup.NOT_TO_REVIEW;
            });
        } catch (SQLException e) {
            return SessionLookup.NOT_AVAILABLE;
        }
    }

    /** The products to check: differences that no store manager has checked yet, oldest first. */
    @Override
    public Page<StockDifference> listStockDifferences(int limit, int offset) {
        return page("SELECT d.difference_id, d.item_id, p.name, d.register_id, d.transaction_id, d.missing_quantity, d.recorded_at"
                + " FROM stock_difference d JOIN product p ON p.item_id = d.item_id WHERE NOT d.is_checked"
                + " ORDER BY d.recorded_at, d.difference_id",
                r -> new StockDifference(r.getLong(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5), r.getInt(6),
                        SqliteDatabase.instant(r, "recorded_at")), limit, offset);
    }

    @Override
    public Page<SessionToReview> listSessionsToReview(int limit, int offset) {
        return page("SELECT session_id, register_id, employee_id, start_time, end_time, difference_cents, is_interrupted"
                + " FROM cashier_session WHERE to_review ORDER BY start_time, session_id",
                r -> new SessionToReview(r.getString(1), r.getString(2), r.getString(3), SqliteDatabase.instant(r, "start_time"),
                        SqliteDatabase.instant(r, "end_time"), SqliteDatabase.money(r, "difference_cents"), r.getBoolean(7)),
                limit, offset);
    }

    /** The review is written only while the session is still to review, so two store managers cannot both write it (Contract 29). */
    @Override
    public StoreResult recordSessionReview(String sessionID, String managerID, String reason) {
        try {
            return inStore(c -> update(c, "UPDATE cashier_session SET to_review = FALSE, reviewed_by = ?, reviewed_at = ?,"
                    + " review_reason = ? WHERE session_id = ? AND to_review", managerID, Instant.now(), reason, sessionID) == 1
                            ? StoreResult.OK : StoreResult.NOT_TO_REVIEW);
        } catch (SQLException e) {
            return StoreResult.NOT_AVAILABLE;
        }
    }

    @Override
    public Page<RentalConflict> listRentalConflicts(int limit, int offset) {
        return page("SELECT conflict_id, serial_number, transaction_id, other_transaction_id, found_at FROM sync_conflict"
                + " WHERE NOT is_resolved ORDER BY found_at, conflict_id",
                r -> new RentalConflict(r.getString(1), r.getString(2), r.getString(3), r.getString(4),
                        SqliteDatabase.instant(r, "found_at")), limit, offset);
    }

    /**
     * The rental that was already in the store database ({@code other_transaction_id}) keeps the item. The rental that was
     * found at the synchronisation ({@code transaction_id}) is closed with new rows (DR-04): a rental return of every line
     * that is still open (condition CONFLICT, no late fee) and a refund of its fee, its tax and its deposit in full. The two
     * original transactions are not changed. A rental without open lines (returned, or closed by another conflict of the same
     * rental) is not closed again: only the conflict is marked. NOT_TO_REVIEW: there is no conflict to resolve with this ID.
     *
     * <p>The rental return is made at this register, in its last cashier session. The refund of a cash or check rental is
     * CASH_PAID, approved by the store manager (FR-25); the refund of a card rental is PENDING, and the answer has the
     * request for the Payment Service. The same rows are saved in the local database with the Accounting record (AD-06), so
     * the queue of this register sends it and a pending refund is listed at this register. They are saved as the last step
     * before the commit of the store database: a failure of the local database undoes everything. When only the commit
     * fails, the conflict stays open and resolving it again uses the same transaction ID, which the Accounting System
     * keeps once (IR-07).
     */
    @Override
    public ConflictResolution resolveRentalConflict(String conflictID, String managerID, String reason) {
        try {
            return inStore(c -> {
                List<String[]> conflict = query(c, "SELECT transaction_id, other_transaction_id FROM sync_conflict"
                        + " WHERE conflict_id = ? AND NOT is_resolved FOR UPDATE",
                        r -> new String[] {r.getString(1), r.getString(2)}, conflictID);
                if (conflict.isEmpty()) {
                    return ConflictResolution.refused(StoreResult.NOT_TO_REVIEW);
                }
                update(c, "UPDATE sync_conflict SET is_resolved = TRUE, kept_transaction_id = ?, resolved_by = ?, resolved_at = ?,"
                        + " resolution_reason = ? WHERE conflict_id = ?", conflict.get(0)[1], managerID, Instant.now(), reason, conflictID);
                Optional<RentalClosing> closing = closingOf(c, conflict.get(0)[0], managerID, reason);
                if (closing.isEmpty()) {
                    return ConflictResolution.resolved(null);
                }
                // the session goes up with its own record; it may still wait in the list
                insertRows(c, "cashier_session", SESSION_COLUMNS,
                        localRows("cashier_session", SESSION_COLUMNS, "session_id", closing.get().sessionID()),
                        "ON CONFLICT (session_id) DO NOTHING");
                closing.get().save((sql, params) -> update(c, sql, params));
                local.inTransaction(l -> {
                    if (closing.get().save((sql, params) -> SqliteDatabase.update(l, sql, params))) {
                        SqliteAccountingQueue.insert(l, closing.get().accountingRecord());
                    }
                    return null;
                });
                return ConflictResolution.resolved(closing.get().cardRefund());
            });
        } catch (SQLException e) {
            return ConflictResolution.refused(StoreResult.NOT_AVAILABLE);
        }
    }

    /** What closes the rental; empty when the rental has no open line. */
    private Optional<RentalClosing> closingOf(Connection c, String rentalID, String managerID, String reason) throws SQLException {
        List<ClosedLine> lines = query(c, "SELECT line_no, rental_fee_cents, fee_tax_cents, deposit_cents FROM rental_line l"
                + " WHERE transaction_id = ? AND NOT EXISTS (SELECT 1 FROM rental_return_line rr"
                + " WHERE rr.rental_transaction_id = l.transaction_id AND rr.rental_line_no = l.line_no) ORDER BY line_no",
                r -> new ClosedLine(r.getInt(1), SqliteDatabase.money(r, "rental_fee_cents"), SqliteDatabase.money(r, "fee_tax_cents"),
                        SqliteDatabase.money(r, "deposit_cents")), rentalID);
        if (lines.isEmpty()) {
            return Optional.empty();
        }
        String sessionID = local.inTransaction(l -> SqliteDatabase.query(l, "SELECT session_id FROM cashier_session WHERE register_id = ?"
                + " ORDER BY start_time DESC LIMIT 1", r -> r.getString(1), registerID)).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("This register has no cashier session: a rental conflict cannot be resolved here"));
        return query(c, "SELECT t.customer_id, t.tax_to_correct, p.tender, p.payment_reference FROM pos_transaction t"
                + " LEFT JOIN payment p ON p.transaction_id = t.transaction_id WHERE t.transaction_id = ? ORDER BY p.payment_id LIMIT 1",
                r -> new RentalClosing(rentalID, sessionID, r.getString(1), r.getBoolean(2),
                        r.getString(3) == null ? TenderType.CASH : TenderType.valueOf(r.getString(3)), r.getString(4), lines, managerID,
                        reason, Instant.now()), rentalID).stream().findFirst();
    }

    /** A line of a rental that a conflict closes: all of it is refunded. */
    private record ClosedLine(int lineNo, Money fee, Money tax, Money deposit) {
        Money refund() {
            return fee.plus(tax).plus(deposit);
        }
    }

    /** An INSERT in the store database or in the local database; answers the number of rows. */
    @FunctionalInterface
    private interface Writer {
        int write(String sql, Object... params) throws SQLException;
    }

    /** The rental return {@code <rental>-X} that closes a rental after a conflict, with its refund; the same rows in both databases. */
    private record RentalClosing(String rentalID, String sessionID, String customerID, boolean taxToCorrect, TenderType tender,
                                 String paymentReference, List<ClosedLine> lines, String managerID, String reason, Instant at) {

        String transactionID() {
            return rentalID + "-X";
        }

        private Money sum(java.util.function.Function<ClosedLine, Money> amount) {
            return lines.stream().map(amount).reduce(Money.ZERO, Money::plus);
        }

        /** False when the rental return was saved before (nothing is changed). */
        boolean save(Writer w) throws SQLException {
            if (customerID != null) {
                w.write("INSERT INTO customer (customer_id) VALUES (?) ON CONFLICT DO NOTHING", customerID);
            }
            if (w.write("INSERT INTO pos_transaction (transaction_id, type, session_id, customer_id, created_at, subtotal_cents, tax_cents,"
                    + " total_cents, is_complete, tax_to_correct) VALUES (?, 'RENTAL_RETURN', ?, ?, ?, ?, ?, ?, ?, ?)"
                    + " ON CONFLICT (transaction_id) DO NOTHING", transactionID(), sessionID, customerID, at, sum(ClosedLine::fee),
                    sum(ClosedLine::tax), sum(ClosedLine::refund), true, taxToCorrect) == 0) {
                return false;
            }
            for (ClosedLine l : lines) {
                w.write("INSERT INTO rental_return_line (transaction_id, line_no, rental_transaction_id, rental_line_no, returned_at,"
                        + " condition, days_late, late_fee_cents, late_fee_tax_cents, amount_kept_cents, amount_due_cents,"
                        + " refund_total_cents, confirmed_by) VALUES (?, ?, ?, ?, ?, 'CONFLICT', 0, 0, 0, 0, 0, ?, ?)",
                        transactionID(), l.lineNo(), rentalID, l.lineNo(), at, l.refund(), managerID);
            }
            String refundID = transactionID() + "-R";
            boolean card = tender == TenderType.CREDIT_CARD;
            w.write("INSERT INTO refund (refund_id, transaction_id, amount_cents, tender) VALUES (?, ?, ?, ?)", refundID, transactionID(),
                    sum(ClosedLine::refund), tender.name());
            w.write("INSERT INTO refund_status (refund_id, status_no, status, reference, changed_at, approved_by, approval_reason)"
                    + " VALUES (?, 1, ?, NULL, ?, ?, ?)", refundID, card ? "PENDING" : "CASH_PAID", at, card ? null : managerID,
                    card ? null : reason);
            return true;
        }

        /**
         * IR-06: the record gives back the amounts of the record of the rental, so its type is RETURN, as the refund of a
         * sale. The amounts of a RENTAL_RETURN are a late fee that the customer pays.
         */
        AccountingRecord accountingRecord() {
            return new AccountingRecord(transactionID(), "RETURN", at, sum(ClosedLine::fee), sum(ClosedLine::tax), sum(ClosedLine::refund),
                    taxToCorrect, tender, null);
        }

        /** The refund to ask to the Payment Service (IR-03); null when the rental was not paid by card. */
        RefundRequest cardRefund() {
            return tender == TenderType.CREDIT_CARD
                    ? new RefundRequest(transactionID(), paymentReference, sum(ClosedLine::refund)) : null;
        }
    }

    @Override
    public StoreResult changeSetting(String key, String value, String managerID) {
        try {
            inStore(c -> update(c, "INSERT INTO settings (setting_key, setting_value, updated_at) VALUES (?, ?, ?)"
                    + " ON CONFLICT (setting_key) DO UPDATE SET setting_value = EXCLUDED.setting_value, updated_at = EXCLUDED.updated_at",
                    key, value, Instant.now()));
            return StoreResult.OK;
        } catch (SQLException e) {
            return StoreResult.NOT_AVAILABLE;
        }
    }

    /**
     * IR-17: one store database transaction, so the old catalog is kept when anything fails. The catalog file has no stock
     * (issue #74): a product that is new starts with stock 0 whatever the object says, and the stock level of a product
     * that is there is not changed (it changes by quantities only).
     * An item that is RENTED keeps its status; any other item gets the status of the file (an item under maintenance becomes
     * AVAILABLE only when the file says so, data_model.md §4.1); the product of an item is never changed. A product or an item that is not in the file is marked as not
     * active (DR-16), unless the file has no products at all. The name and date of the file are written in the same transaction.
     */
    @Override
    public StoreResult writeCatalog(Catalog catalog, CatalogFileInfo file, String managerID) {
        try {
            inStore(c -> {
                List<String> productIDs = new ArrayList<>();
                for (ProductDescription p : catalog.products()) {
                    productIDs.add(p.getItemID());
                    Long fee = null;
                    Long deposit = null;
                    if (p.isRentable()) {
                        fee = p.rentalData().feePerDay().cents();
                        deposit = p.rentalData().deposit().cents();
                    }
                    update(c, "INSERT INTO product (item_id, name, price_cents, stock_level, reorder_threshold, is_rentable,"
                            + " rental_fee_per_day_cents, deposit_cents, is_active) VALUES (?, ?, ?, 0, ?, ?, ?, ?, TRUE)"
                            + " ON CONFLICT (item_id) DO UPDATE SET name = EXCLUDED.name, price_cents = EXCLUDED.price_cents,"
                            + " reorder_threshold = EXCLUDED.reorder_threshold, is_rentable = EXCLUDED.is_rentable,"
                            + " rental_fee_per_day_cents = EXCLUDED.rental_fee_per_day_cents, deposit_cents = EXCLUDED.deposit_cents,"
                            + " is_active = TRUE", p.getItemID(), p.getName(), p.getPrice(), p.getReorderThreshold(),
                            p.isRentable(), fee, deposit);
                }
                List<String> serials = new ArrayList<>();
                for (Item i : catalog.items()) {
                    serials.add(i.getSerialNumber());
                    update(c, "INSERT INTO item (serial_number, item_id, status, is_active) VALUES (?, ?, ?, TRUE)"
                            + " ON CONFLICT (serial_number) DO UPDATE SET is_active = TRUE,"
                            + " status = CASE WHEN item.status = 'RENTED' THEN item.status ELSE EXCLUDED.status END",
                            i.getSerialNumber(), i.description().getItemID(), i.status().name());
                }
                if (!productIDs.isEmpty()) {
                    try (PreparedStatement ps = c.prepareStatement("UPDATE product SET is_active = FALSE WHERE NOT (item_id = ANY (?))")) {
                        ps.setArray(1, c.createArrayOf("text", productIDs.toArray()));
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = c.prepareStatement("UPDATE item SET is_active = FALSE WHERE NOT (serial_number = ANY (?))")) {
                        ps.setArray(1, c.createArrayOf("text", serials.toArray()));
                        ps.executeUpdate();
                    }
                }
                Instant now = Instant.now();
                String upsert = "INSERT INTO settings (setting_key, setting_value, updated_at) VALUES (?, ?, ?) ON CONFLICT (setting_key)"
                        + " DO UPDATE SET setting_value = EXCLUDED.setting_value, updated_at = EXCLUDED.updated_at";
                update(c, upsert, "catalog_file_name", file.name(), now);
                update(c, upsert, "catalog_file_date", file.date().toString(), now);
                return null;
            });
            return StoreResult.OK;
        } catch (SQLException e) {
            return StoreResult.NOT_AVAILABLE;
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------------------------------------------------

    /** Runs the work in one store database transaction on a new connection: commit when it ends, rollback when it fails. */
    private <T> T inStore(StoreWork<T> work) throws SQLException {
        try (Connection c = store.open()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    c.rollback();
                } catch (SQLException rollbackFailed) {
                    e.addSuppressed(rollbackFailed);
                }
                throw e;
            }
        }
    }

    private <T> Page<T> page(String sql, SqliteDatabase.RowMapper<T> mapper, int limit, int offset) {
        if (limit < 1 || offset < 0) {
            throw new IllegalArgumentException("limit must be at least 1 and offset 0 or more");
        }
        try {
            List<T> rows = inStore(c -> query(c, sql + " LIMIT ? OFFSET ?", mapper, limit + 1, offset));
            boolean more = rows.size() > limit;
            return Page.of(more ? rows.subList(0, limit) : rows, more);
        } catch (SQLException e) {
            return Page.notAvailable();
        }
    }

    /** "08xxx" is the class of the connection errors of PostgreSQL: the store database cannot be reached. */
    private static boolean isConnectionProblem(SQLException e) {
        String state = e.getSQLState();
        return state == null || state.startsWith("08") || e.getCause() instanceof java.io.IOException;
    }

    private static Long nullableLong(java.sql.ResultSet r, int column) throws SQLException {
        long value = r.getLong(column);
        return r.wasNull() ? null : value;
    }

    private static <T> List<T> query(Connection c, String sql, SqliteDatabase.RowMapper<T> mapper, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
                return rows;
            }
        }
    }

    private static int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    /** Binds with the types of PostgreSQL: boolean, timestamptz, date and bigint (the local database keeps them as 0/1 and text). */
    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            int n = i + 1;
            if (p instanceof Instant t) {
                ps.setObject(n, OffsetDateTime.ofInstant(t, ZoneOffset.UTC));
            } else if (p instanceof Money m) {
                ps.setLong(n, m.cents());
            } else if (p instanceof LocalDate d) {
                ps.setObject(n, d);
            } else if (p == null) {
                ps.setObject(n, null);
            } else {
                ps.setObject(n, p);
            }
        }
    }
}
