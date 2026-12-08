package com.newera.pos.technical.storage;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.CheckPayment;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.domain.transactions.Transaction;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * TransactionReader: reads a completed sale or rental, the open rentals and the returned quantities from the tables of the
 * data model. The SQL is the same for the local database (SQLite) and the store database (PostgreSQL), because the tables
 * and columns are the same (data_model.md); it is used by {@link SqliteTransactionRepository} and by
 * {@link JdbcStoreDatabaseSync}. The store database also reads "at the other registers": the sessions of one register are left out.
 */
final class TransactionReader {

    private TransactionReader() {
    }

    /** A sale or a rental; empty for an unknown ID and for the types that are not read back (return, rental return). */
    static Optional<Transaction> find(Connection c, String transactionID) throws SQLException {
        List<String> types = SqliteDatabase.query(c, "SELECT type FROM pos_transaction WHERE transaction_id = ?",
                r -> r.getString(1), transactionID);
        if (types.isEmpty()) {
            return Optional.empty();
        }
        return switch (types.get(0)) {
            case "SALE" -> Optional.<Transaction>of(readSale(c, transactionID));
            case "RENTAL" -> Optional.<Transaction>of(readRental(c, transactionID));
            default -> Optional.empty();
        };
    }

    static Sale readSale(Connection c, String id) throws SQLException {
        List<Object[]> head = SqliteDatabase.query(c,
                "SELECT created_at, tax_to_correct, total_cents FROM pos_transaction WHERE transaction_id = ?",
                r -> new Object[] {SqliteDatabase.instant(r, "created_at"), r.getBoolean("tax_to_correct"),
                        SqliteDatabase.money(r, "total_cents")}, id);
        List<StoredSale.Line> lines = SqliteDatabase.query(c,
                "SELECT l.quantity, l.unit_price_cents, l.tax_cents, l.price_overridden_by, p.item_id, p.name, p.stock_level,"
                        + " p.reorder_threshold, p.is_rentable, p.rental_fee_per_day_cents, p.deposit_cents"
                        + " FROM sale_line l JOIN product p ON p.item_id = l.item_id WHERE l.transaction_id = ? ORDER BY l.line_no",
                r -> new StoredSale.Line(new ProductDescription(r.getString("item_id"), r.getString("name"),
                        SqliteDatabase.money(r, "unit_price_cents"), r.getInt("stock_level"), r.getInt("reorder_threshold"),
                        r.getBoolean("is_rentable"), SqliteDatabase.money(r, "rental_fee_per_day_cents"),
                        SqliteDatabase.money(r, "deposit_cents")), r.getInt("quantity"), SqliteDatabase.money(r, "tax_cents"),
                        r.getString("price_overridden_by")), id);
        StoredSale sale = new StoredSale(id, (Instant) head.get(0)[0], lines, (Boolean) head.get(0)[1], (Money) head.get(0)[2]);
        readPayment(c, id).ifPresent(sale::setPayment);
        return sale;
    }

    static Rental readRental(Connection c, String id) throws SQLException {
        List<Object[]> head = SqliteDatabase.query(c,
                "SELECT created_at, tax_to_correct, total_cents, customer_id FROM pos_transaction WHERE transaction_id = ?",
                r -> new Object[] {SqliteDatabase.instant(r, "created_at"), r.getBoolean("tax_to_correct"),
                        SqliteDatabase.money(r, "total_cents"), r.getString("customer_id")}, id);
        List<StoredRental.Line> lines = SqliteDatabase.query(c,
                "SELECT l.serial_number, l.rental_period_days, l.rental_fee_cents, l.fee_tax_cents, l.deposit_cents, i.status, p.item_id,"
                        + " p.name, p.price_cents, p.stock_level, p.reorder_threshold,"
                        + " EXISTS (SELECT 1 FROM rental_return_line rr WHERE rr.rental_transaction_id = l.transaction_id"
                        + "   AND rr.rental_line_no = l.line_no) AS closed"
                        + " FROM rental_line l JOIN item i ON i.serial_number = l.serial_number JOIN product p ON p.item_id = i.item_id"
                        + " WHERE l.transaction_id = ? ORDER BY l.line_no",
                r -> {
                    int days = r.getInt("rental_period_days");
                    Money fee = SqliteDatabase.money(r, "rental_fee_cents");
                    Money perDay = Money.ofCents(fee.cents() / days);
                    ProductDescription description = new ProductDescription(r.getString("item_id"), r.getString("name"),
                            SqliteDatabase.money(r, "price_cents"), r.getInt("stock_level"), r.getInt("reorder_threshold"), true, perDay,
                            SqliteDatabase.money(r, "deposit_cents"));
                    Item item = new Item(r.getString("serial_number"), ItemStatus.valueOf(r.getString("status")), description);
                    return new StoredRental.Line(item, days, SqliteDatabase.money(r, "fee_tax_cents"), r.getBoolean("closed"));
                }, id);
        StoredRental rental = new StoredRental(id, (Instant) head.get(0)[0], (String) head.get(0)[3], lines, (Boolean) head.get(0)[1],
                (Money) head.get(0)[2]);
        readPayment(c, id).ifPresent(rental::setPayment);
        return rental;
    }

    private static Optional<Payment> readPayment(Connection c, String transactionID) throws SQLException {
        return SqliteDatabase.query(c,
                "SELECT tender, amount_cents, paid_at, cash_tendered_cents, card_last4, authorization_code, payment_reference"
                        + " FROM payment WHERE transaction_id = ?",
                r -> {
                    Money amount = SqliteDatabase.money(r, "amount_cents");
                    Instant at = SqliteDatabase.instant(r, "paid_at");
                    return switch (TenderType.valueOf(r.getString("tender"))) {
                        case CASH -> (Payment) new CashPayment(amount, at, SqliteDatabase.money(r, "cash_tendered_cents"));
                        case CREDIT_CARD -> new CreditCardPayment(amount, at, r.getString("card_last4"),
                                r.getString("authorization_code"), r.getString("payment_reference"));
                        case CHECK -> new CheckPayment(amount, at, r.getString("authorization_code"));
                    };
                }, transactionID).stream().findFirst();
    }

    /** The quantity already returned for each line of the sale, by the sessions of the other registers (all of them when the register is null). */
    static Map<Integer, Integer> returnedQuantities(Connection c, String receiptNumber, String exceptRegisterID) throws SQLException {
        Map<Integer, Integer> result = new HashMap<>();
        String sql = "SELECT l.original_line_no, SUM(l.quantity) AS n FROM return_line l"
                + (exceptRegisterID == null ? "" : " JOIN pos_transaction t ON t.transaction_id = l.transaction_id"
                        + " JOIN cashier_session s ON s.session_id = t.session_id AND s.register_id <> ?")
                + " WHERE l.original_transaction_id = ? GROUP BY l.original_line_no";
        Object[] params = exceptRegisterID == null ? new Object[] {receiptNumber} : new Object[] {exceptRegisterID, receiptNumber};
        SqliteDatabase.query(c, sql, r -> result.put(r.getInt("original_line_no"), r.getInt("n")), params);
        return result;
    }

    /** The rentals with at least one line without a rental return line. */
    private static final String OPEN_RENTALS = "SELECT DISTINCT t.transaction_id, t.created_at FROM pos_transaction t"
            + " JOIN rental_line l ON l.transaction_id = t.transaction_id WHERE t.type = 'RENTAL'"
            + " AND NOT EXISTS (SELECT 1 FROM rental_return_line rr WHERE rr.rental_transaction_id = l.transaction_id"
            + " AND rr.rental_line_no = l.line_no)";

    private static final String NOT_OF_REGISTER = " AND t.session_id NOT IN (SELECT session_id FROM cashier_session WHERE register_id = ?)";

    /** The open rentals of the customer; {@code exceptRegisterID} null for all registers. */
    static List<Rental> openRentalsOfCustomer(Connection c, String customerID, String exceptRegisterID) throws SQLException {
        return readRentals(c, OPEN_RENTALS + " AND t.customer_id = ?" + (exceptRegisterID == null ? "" : NOT_OF_REGISTER)
                + " ORDER BY t.created_at, t.transaction_id", exceptRegisterID == null ? new Object[] {customerID}
                        : new Object[] {customerID, exceptRegisterID});
    }

    /** The open rental of the item (the last one, when a conflict made two); {@code exceptRegisterID} null for all registers. */
    static Optional<Rental> openRentalOfItem(Connection c, String serialNumber, String exceptRegisterID) throws SQLException {
        return readRentals(c, OPEN_RENTALS + " AND l.serial_number = ?" + (exceptRegisterID == null ? "" : NOT_OF_REGISTER)
                + " ORDER BY t.created_at DESC, t.transaction_id DESC", exceptRegisterID == null ? new Object[] {serialNumber}
                        : new Object[] {serialNumber, exceptRegisterID}).stream().findFirst();
    }

    private static List<Rental> readRentals(Connection c, String sql, Object... params) throws SQLException {
        List<Rental> rentals = new ArrayList<>();
        for (String id : SqliteDatabase.query(c, sql, r -> r.getString("transaction_id"), params)) {
            rentals.add(readRental(c, id));
        }
        return rentals;
    }
}
