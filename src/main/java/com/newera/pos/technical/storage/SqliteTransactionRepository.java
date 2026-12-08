package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.CheckPayment;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.Payment;
import com.newera.pos.domain.payments.Refund;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Customer;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalLineItem;
import com.newera.pos.domain.transactions.Return;
import com.newera.pos.domain.transactions.ReturnLineItem;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.domain.transactions.SaleLineItem;
import com.newera.pos.domain.transactions.Transaction;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * SqliteTransactionRepository: the completed transactions of this register in the local database (design class
 * diagram, diagram 3b; tables {@code pos_transaction}, {@code sale_line}, {@code return_line}, {@code rental_line},
 * {@code payment}, {@code refund}, {@code refund_status}, {@code open_authorization}).
 *
 * <p>{@link #saveCompleted} is one database transaction (AD-05, AD-06): the transaction with its lines, payment and
 * refund, the stock level or the item status, the last transaction of the register, the Accounting record and the entry
 * of {@code store_sync_list}. Either everything is saved or nothing. Line numbers are saved as the position of the line
 * (1, 2, 3 ...), so a line keeps its number when the transaction is read back. A completed row is never changed (DR-04),
 * except the refund status, which only gets new rows.
 *
 * <p>Sales and rentals are read back ({@link #find}, the open rentals). Returns and rental returns are only saved:
 * a rental return cannot be saved before the class {@code RentalReturn} (UC5) has its getters.
 */
public class SqliteTransactionRepository implements TransactionRepository {

    private final SqliteDatabase db;
    private final String registerID;

    public SqliteTransactionRepository(SqliteDatabase db, String registerID) {
        this.db = db;
        this.registerID = registerID;
    }

    // ---- numbers ----

    @Override
    public String nextTransactionID() {
        return next("transaction_counter", "");
    }

    @Override
    public String nextCustomerID() {
        return next("customer_counter", "C");
    }

    private String next(String counter, String letter) {
        return db.inTransaction(c -> {
            int rows = SqliteDatabase.update(c, "UPDATE register_state SET " + counter + " = " + counter + " + 1 WHERE register_id = ?",
                    registerID);
            if (rows == 0) {
                throw new IllegalStateException("The register " + registerID + " is not known: ensureRegister comes first");
            }
            int n = SqliteDatabase.query(c, "SELECT " + counter + " FROM register_state WHERE register_id = ?",
                    r -> r.getInt(1), registerID).get(0);
            return String.format("%s-%s%06d", registerID, letter, n);
        });
    }

    // ---- save ----

    @Override
    public void saveCompleted(Transaction t, AccountingRecord record) {
        if (!t.isComplete()) {
            throw new IllegalStateException("The transaction " + t.transactionID() + " is not complete");
        }
        if (!(t instanceof Sale || t instanceof Return || t instanceof Rental)) {
            throw new UnsupportedOperationException("Saving a " + t.transactionType() + " is not written yet");
        }
        db.inTransaction(c -> {
            String sessionID = SqliteDatabase.query(c,
                    "SELECT session_id FROM cashier_session WHERE register_id = ? AND end_time IS NULL ORDER BY start_time DESC LIMIT 1",
                    r -> r.getString(1), registerID).stream().findFirst()
                    .orElseThrow(() -> new IllegalStateException("No open cashier session: a transaction needs one"));
            String id = t.transactionID();
            Instant created = t.getDateTime() == null ? Instant.now() : t.getDateTime();
            String customerID = t instanceof Rental rental && rental.customer() != null ? rental.customer().getCustomerID() : null;
            if (customerID != null) {
                SqliteDatabase.update(c, "INSERT OR IGNORE INTO customer (customer_id) VALUES (?)", customerID);
            }
            String originalID = t instanceof Return ret ? ret.sale().getReceiptNumber() : null;
            SqliteDatabase.update(c,
                    "INSERT INTO pos_transaction (transaction_id, type, session_id, customer_id, created_at, subtotal_cents, tax_cents,"
                            + " total_cents, is_complete, tax_to_correct, original_transaction_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)",
                    id, t.transactionType(), sessionID, customerID, created, t.getSubtotal(), t.getTax(), t.getTotal(),
                    t.isTaxToBeCorrected(), originalID);
            if (t instanceof Sale sale) {
                saveSale(c, sale);
            } else if (t instanceof Return ret) {
                saveReturn(c, ret, created);
            } else if (t instanceof Rental rental) {
                saveRental(c, rental);
            }
            if (t.getPayment() != null) {
                savePayment(c, id, t.getPayment());
            }
            SqliteDatabase.update(c, "UPDATE register_state SET last_transaction_id = ? WHERE register_id = ?", id, registerID);
            SqliteAccountingQueue.insert(c, record);
            SqliteDatabase.update(c, "INSERT INTO store_sync_list (kind, record_id, queued_at) VALUES ('TRANSACTION', ?, ?)",
                    id, Instant.now());
            return null;
        });
    }

    private static void saveSale(Connection c, Sale sale) throws SQLException {
        int n = 0;
        for (SaleLineItem l : sale.lines()) {
            n++;
            SqliteDatabase.update(c,
                    "INSERT INTO sale_line (transaction_id, line_no, item_id, quantity, unit_price_cents, tax_cents, price_overridden_by)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                    sale.transactionID(), n, l.getProduct().getItemID(), l.getQuantity(), l.getUnitPrice(), l.getTax(),
                    l.getPriceApprovedBy() == null ? null : l.getPriceApprovedBy().getEmployeeID());
            // the stock level is an estimate: it never goes below 0 (the difference is found at the next count, FR-68)
            SqliteDatabase.update(c, "UPDATE product SET stock_level = MAX(stock_level - ?, 0) WHERE item_id = ?",
                    l.getQuantity(), l.getProduct().getItemID());
        }
    }

    private static void saveReturn(Connection c, Return ret, Instant created) throws SQLException {
        int n = 0;
        for (ReturnLineItem l : ret.lines()) {
            n++;
            SaleLineItem saleLine = l.getSaleLine();
            SqliteDatabase.update(c,
                    "INSERT INTO return_line (transaction_id, line_no, original_transaction_id, original_line_no, quantity, condition,"
                            + " price_paid_cents, refund_cents, refund_tax_cents) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    ret.transactionID(), n, ret.sale().getReceiptNumber(), saleLine.getLineNumber(), l.getQuantity(),
                    l.getCondition().name(), saleLine.getUnitPrice().times(BigDecimal.valueOf(l.getQuantity())), l.refundValue(),
                    l.refundTax());
            if (l.isResellable()) {
                SqliteDatabase.update(c, "UPDATE product SET stock_level = stock_level + ? WHERE item_id = ?", l.getQuantity(),
                        saleLine.getProduct().getItemID());
            }
        }
        Refund refund = ret.refund();
        if (refund != null) {
            String refundID = ret.transactionID() + "-R";
            SqliteDatabase.update(c, "INSERT INTO refund (refund_id, transaction_id, amount_cents, tender) VALUES (?, ?, ?, ?)",
                    refundID, ret.transactionID(), refund.getAmount(), refund.getTender().name());
            SqliteDatabase.update(c,
                    "INSERT INTO refund_status (refund_id, status_no, status, reference, changed_at) VALUES (?, 1, ?, ?, ?)",
                    refundID, refund.getState().name(), refund.getReference(), created);
        }
    }

    private static void saveRental(Connection c, Rental rental) throws SQLException {
        List<RentalLineItem> lines = rental.lines();
        Money fees = Money.ZERO;
        for (RentalLineItem l : lines) {
            fees = fees.plus(l.rentalFee());
        }
        Money taxLeft = rental.getTax();
        int n = 0;
        for (RentalLineItem l : lines) {
            n++;
            // the rental has one tax; it is shared between the lines in proportion to their fee, the last line gets the rest
            Money lineTax = n == lines.size() || fees.cents() == 0 ? taxLeft
                    : rental.getTax().times(BigDecimal.valueOf(l.rentalFee().cents()).divide(BigDecimal.valueOf(fees.cents()), 10,
                            java.math.RoundingMode.HALF_UP));
            taxLeft = taxLeft.minus(lineTax);
            SqliteDatabase.update(c,
                    "INSERT INTO rental_line (transaction_id, line_no, serial_number, rental_period_days, rental_fee_cents, fee_tax_cents,"
                            + " due_date, deposit_cents) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    rental.transactionID(), n, l.item().getSerialNumber(), l.rentalPeriodDays(), l.rentalFee(), lineTax,
                    l.dueDate().toString(), l.deposit());
            SqliteDatabase.update(c, "UPDATE item SET status = 'RENTED' WHERE serial_number = ?", l.item().getSerialNumber());
        }
    }

    private static void savePayment(Connection c, String transactionID, Payment p) throws SQLException {
        Money tendered = null;
        Money change = null;
        String last4 = null;
        String authorization = null;
        String reference = null;
        if (p instanceof CashPayment cash) {
            tendered = cash.getAmountTendered();
            change = cash.getChangeDue();
        } else if (p instanceof CreditCardPayment card) {
            last4 = card.getLast4();
            authorization = card.getAuthorizationCode();
            reference = card.getPaymentReference();
        } else if (p instanceof CheckPayment check) {
            authorization = check.getAuthorizationCode();
        }
        SqliteDatabase.update(c,
                "INSERT INTO payment (payment_id, transaction_id, tender, amount_cents, paid_at, cash_tendered_cents, change_due_cents,"
                        + " card_last4, authorization_code, payment_reference) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                transactionID + "-P", transactionID, p.tender().name(), p.getAmount(),
                p.getDateTime() == null ? Instant.now() : p.getDateTime(), tendered, change, last4, authorization, reference);
    }

    // ---- read ----

    @Override
    public Optional<Transaction> find(String transactionID) {
        return db.inTransaction(c -> {
            List<String> types = SqliteDatabase.query(c, "SELECT type FROM pos_transaction WHERE transaction_id = ?",
                    r -> r.getString(1), transactionID);
            if (types.isEmpty()) {
                return Optional.<Transaction>empty();
            }
            return switch (types.get(0)) {
                case "SALE" -> Optional.<Transaction>of(readSale(c, transactionID));
                case "RENTAL" -> Optional.<Transaction>of(readRental(c, transactionID));
                default -> Optional.<Transaction>empty();
            };
        });
    }

    private static Sale readSale(Connection c, String id) throws SQLException {
        List<Object[]> head = SqliteDatabase.query(c,
                "SELECT created_at, tax_to_correct, total_cents FROM pos_transaction WHERE transaction_id = ?",
                r -> new Object[] {SqliteDatabase.instant(r, "created_at"), r.getInt("tax_to_correct") == 1,
                        SqliteDatabase.money(r, "total_cents")}, id);
        List<StoredSale.Line> lines = SqliteDatabase.query(c,
                "SELECT l.quantity, l.unit_price_cents, l.tax_cents, l.price_overridden_by, p.item_id, p.name, p.stock_level,"
                        + " p.reorder_threshold, p.is_rentable, p.rental_fee_per_day_cents, p.deposit_cents"
                        + " FROM sale_line l JOIN product p ON p.item_id = l.item_id WHERE l.transaction_id = ? ORDER BY l.line_no",
                r -> new StoredSale.Line(new ProductDescription(r.getString("item_id"), r.getString("name"),
                        SqliteDatabase.money(r, "unit_price_cents"), r.getInt("stock_level"), r.getInt("reorder_threshold"),
                        r.getInt("is_rentable") == 1, SqliteDatabase.money(r, "rental_fee_per_day_cents"),
                        SqliteDatabase.money(r, "deposit_cents")), r.getInt("quantity"), SqliteDatabase.money(r, "tax_cents"),
                        r.getString("price_overridden_by")), id);
        StoredSale sale = new StoredSale(id, (Instant) head.get(0)[0], lines, (Boolean) head.get(0)[1], (Money) head.get(0)[2]);
        readPayment(c, id).ifPresent(sale::setPayment);
        return sale;
    }

    private static Rental readRental(Connection c, String id) throws SQLException {
        List<Object[]> head = SqliteDatabase.query(c,
                "SELECT created_at, tax_to_correct, total_cents, customer_id FROM pos_transaction WHERE transaction_id = ?",
                r -> new Object[] {SqliteDatabase.instant(r, "created_at"), r.getInt("tax_to_correct") == 1,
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
                    return new StoredRental.Line(item, days, SqliteDatabase.money(r, "fee_tax_cents"), r.getInt("closed") == 1);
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

    @Override
    public Optional<Customer> findCustomer(String customerID) {
        return db.inTransaction(c -> SqliteDatabase.query(c, "SELECT customer_id FROM customer WHERE customer_id = ?",
                r -> new Customer(r.getString(1)), customerID).stream().findFirst());
    }

    @Override
    public Map<Integer, Integer> returnedQuantities(String receiptNumber) {
        return db.inTransaction(c -> {
            Map<Integer, Integer> result = new HashMap<>();
            SqliteDatabase.query(c,
                    "SELECT original_line_no, SUM(quantity) AS n FROM return_line WHERE original_transaction_id = ? GROUP BY original_line_no",
                    r -> result.put(r.getInt("original_line_no"), r.getInt("n")), receiptNumber);
            return result;
        });
    }

    @Override
    public List<Rental> findOpenRentalsOfCustomer(String customerID) {
        return db.inTransaction(c -> readRentals(c, OPEN_RENTALS + " AND t.customer_id = ? ORDER BY t.created_at, t.transaction_id",
                customerID));
    }

    @Override
    public Optional<Rental> findOpenRentalOfItem(String serialNumber) {
        return db.inTransaction(c -> readRentals(c, OPEN_RENTALS + " AND l.serial_number = ? ORDER BY t.created_at DESC, t.transaction_id DESC",
                serialNumber).stream().findFirst());
    }

    /** The rentals with at least one line without a rental return line. */
    private static final String OPEN_RENTALS = "SELECT DISTINCT t.transaction_id, t.created_at FROM pos_transaction t"
            + " JOIN rental_line l ON l.transaction_id = t.transaction_id WHERE t.type = 'RENTAL'"
            + " AND NOT EXISTS (SELECT 1 FROM rental_return_line rr WHERE rr.rental_transaction_id = l.transaction_id"
            + " AND rr.rental_line_no = l.line_no)";

    private static List<Rental> readRentals(Connection c, String sql, Object param) throws SQLException {
        List<Rental> rentals = new ArrayList<>();
        for (String id : SqliteDatabase.query(c, sql, r -> r.getString("transaction_id"), param)) {
            rentals.add(readRental(c, id));
        }
        return rentals;
    }

    // ---- refunds ----

    @Override
    public void addRefundStatus(String refundID, RefundState state, String reference) {
        db.inTransaction(c -> {
            List<Integer> last = SqliteDatabase.query(c, "SELECT max(status_no) FROM refund_status WHERE refund_id = ?",
                    r -> r.getInt(1), refundID);
            if (last.isEmpty() || last.get(0) == 0) {
                throw new IllegalArgumentException("Unknown refund " + refundID);
            }
            SqliteDatabase.update(c,
                    "INSERT INTO refund_status (refund_id, status_no, status, reference, changed_at) VALUES (?, ?, ?, ?, ?)",
                    refundID, last.get(0) + 1, state.name(), reference, Instant.now());
            SqliteDatabase.update(c, "INSERT INTO store_sync_list (kind, record_id, queued_at) VALUES ('REFUND_STATUS', ?, ?)",
                    refundID, Instant.now());
            return null;
        });
    }

    @Override
    public List<PendingRefund> findPendingRefunds(int limit, int offset) {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT r.refund_id, r.transaction_id, r.amount_cents, s.reference, s.changed_at FROM refund r"
                        + " JOIN refund_status s ON s.refund_id = r.refund_id"
                        + " AND s.status_no = (SELECT max(status_no) FROM refund_status WHERE refund_id = r.refund_id)"
                        + " WHERE s.status = 'PENDING' ORDER BY s.changed_at, r.refund_id LIMIT ? OFFSET ?",
                r -> new PendingRefund(r.getString("transaction_id"), r.getString("refund_id"),
                        SqliteDatabase.money(r, "amount_cents"), r.getString("reference"), SqliteDatabase.instant(r, "changed_at")),
                limit, offset));
    }

    // ---- open card authorizations (IR-15) ----

    @Override
    public void saveOpenAuthorization(String transactionID, String paymentReference) {
        db.inTransaction(c -> SqliteDatabase.update(c,
                "INSERT OR REPLACE INTO open_authorization (transaction_id, payment_reference, created_at) VALUES (?, ?, ?)",
                transactionID, paymentReference, Instant.now()));
    }

    @Override
    public void deleteOpenAuthorization(String transactionID) {
        db.inTransaction(c -> SqliteDatabase.update(c, "DELETE FROM open_authorization WHERE transaction_id = ?", transactionID));
    }

    @Override
    public List<String> findOpenAuthorizations() {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT transaction_id FROM open_authorization ORDER BY created_at, transaction_id", r -> r.getString(1)));
    }

    // ---- last receipt ----

    @Override
    public Optional<Receipt> lastReceipt() {
        return db.inTransaction(c -> {
            List<String[]> last = SqliteDatabase.query(c,
                    "SELECT t.transaction_id, t.type FROM pos_transaction t JOIN cashier_session s ON s.session_id = t.session_id"
                            + " WHERE s.register_id = ? AND t.is_complete = 1 ORDER BY t.created_at DESC, t.rowid DESC LIMIT 1",
                    r -> new String[] {r.getString(1), r.getString(2)}, registerID);
            if (last.isEmpty()) {
                return Optional.<Receipt>empty();
            }
            String id = last.get(0)[0];
            return switch (last.get(0)[1]) {
                case "SALE" -> Optional.of(readSale(c, id).getReceipt());
                case "RENTAL" -> Optional.of(readRental(c, id).getReceipt());
                case "RETURN" -> Optional.of(returnReceipt(c, id));
                default -> Optional.<Receipt>empty();
            };
        });
    }

    private static Receipt returnReceipt(Connection c, String id) throws SQLException {
        Object[] head = SqliteDatabase.query(c,
                "SELECT created_at, subtotal_cents, tax_cents, total_cents, tax_to_correct FROM pos_transaction WHERE transaction_id = ?",
                r -> new Object[] {SqliteDatabase.instant(r, "created_at"), SqliteDatabase.money(r, "subtotal_cents"),
                        SqliteDatabase.money(r, "tax_cents"), SqliteDatabase.money(r, "total_cents"), r.getInt("tax_to_correct") == 1},
                id).get(0);
        List<Receipt.Line> lines = SqliteDatabase.query(c,
                "SELECT p.name, l.quantity, s.unit_price_cents, l.refund_cents, l.refund_tax_cents FROM return_line l"
                        + " JOIN sale_line s ON s.transaction_id = l.original_transaction_id AND s.line_no = l.original_line_no"
                        + " JOIN product p ON p.item_id = s.item_id WHERE l.transaction_id = ? ORDER BY l.line_no",
                (ResultSet r) -> new Receipt.Line(r.getString("name"), r.getInt("quantity"), SqliteDatabase.money(r, "unit_price_cents"),
                        SqliteDatabase.money(r, "refund_cents").minus(SqliteDatabase.money(r, "refund_tax_cents"))), id);
        TenderType tender = SqliteDatabase.query(c, "SELECT tender FROM refund WHERE transaction_id = ?",
                r -> TenderType.valueOf(r.getString(1)), id).stream().findFirst().orElse(null);
        return new Receipt(id, "RETURN", (Instant) head[0], lines, (Money) head[1], (Money) head[2], (Money) head[3], (Boolean) head[4],
                tender, null, null, null, null);
    }
}
