package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.RefundRecord;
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
import com.newera.pos.domain.transactions.RentalReturn;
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
 * <p>Sales and rentals are read back ({@link #find}, the open rentals). Returns and rental returns are only saved.
 * A rental return is saved with its one line ({@code rental_return_line}: the rental and the line that come back, the
 * condition, the late fee, the amount kept from the deposit and the refund), its refund, and the status of the item:
 * AVAILABLE when it comes back UNDAMAGED (or in any condition that is not DAMAGED), UNDER_MAINTENANCE when it is DAMAGED.
 * The amounts that the class does not give yet (the rest of UC5 comes in W14) are saved as 0; the subtotal, the tax and the
 * total of the transaction come from {@code complete()}, as for the other kinds of transaction.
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
        if (!(t instanceof Sale || t instanceof Return || t instanceof Rental || t instanceof RentalReturn)) {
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
            if (t instanceof RentalReturn rr && rr.getRentalLine() != null) {
                // the customer of a rental return is the customer of the rental, when the rental is in this database
                customerID = SqliteDatabase.query(c, "SELECT customer_id FROM pos_transaction WHERE transaction_id = ?",
                        r -> r.getString(1), rr.getRentalLine().rentalTransactionID()).stream().findFirst().orElse(null);
            }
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
            } else if (t instanceof RentalReturn rr) {
                saveRentalReturn(c, rr, created);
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
        saveRefund(c, ret.transactionID(), ret.refund(), created);
    }

    /** The refund of a return or of a rental return, written once, with its first status (a later status is a new row). */
    private static void saveRefund(Connection c, String transactionID, Refund refund, Instant created) throws SQLException {
        if (refund != null) {
            String refundID = transactionID + "-R";
            SqliteDatabase.update(c, "INSERT INTO refund (refund_id, transaction_id, amount_cents, tender) VALUES (?, ?, ?, ?)",
                    refundID, transactionID, refund.getAmount(), refund.getTender().name());
            // Contract 9: a cash refund approved before the save records the store manager in its first row
            SqliteDatabase.update(c,
                    "INSERT INTO refund_status (refund_id, status_no, status, reference, changed_at, approved_by, approval_reason)"
                            + " VALUES (?, 1, ?, ?, ?, ?, ?)",
                    refundID, refund.getState().name(), refund.getReference(), created,
                    refund.getApprovedBy() == null ? null : refund.getApprovedBy().getEmployeeID(), refund.getApprovalReason());
        }
    }

    private static void saveRentalReturn(Connection c, RentalReturn rr, Instant created) throws SQLException {
        RentalLineItem line = rr.getRentalLine();
        if (line == null || line.rentalTransactionID() == null) {
            throw new IllegalStateException("The rental return " + rr.transactionID() + " has no rental line");
        }
        if (rr.getCondition() == null) {
            throw new IllegalStateException("The condition of the item was not recorded");
        }
        SqliteDatabase.update(c,
                "INSERT INTO rental_return_line (transaction_id, line_no, rental_transaction_id, rental_line_no, returned_at, condition,"
                        + " damage_note, days_late, late_fee_cents, late_fee_tax_cents, amount_kept_cents, amount_due_cents,"
                        + " refund_total_cents, confirmed_by) VALUES (?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                rr.transactionID(), line.rentalTransactionID(), line.lineNumber(), created, rr.getCondition().name(),
                rr.getDamageNote(), rr.getDaysLate(), orZero(rr.getLateFee()), orZero(rr.getLateFeeTax()), orZero(rr.getAmountKept()),
                orZero(rr.getAmountDue()), orZero(rr.getRefundTotal()),
                rr.getConfirmedBy() == null ? null : rr.getConfirmedBy().getEmployeeID());
        SqliteDatabase.update(c, "UPDATE item SET status = ? WHERE serial_number = ?",
                rr.getCondition() == ItemCondition.DAMAGED ? "UNDER_MAINTENANCE" : "AVAILABLE", line.item().getSerialNumber());
        saveRefund(c, rr.transactionID(), rr.getRefund(), created);
    }

    private static Money orZero(Money m) {
        return m == null ? Money.ZERO : m;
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
        return db.inTransaction(c -> TransactionReader.find(c, transactionID));
    }

    @Override
    public Optional<Customer> findCustomer(String customerID) {
        return db.inTransaction(c -> SqliteDatabase.query(c, "SELECT customer_id FROM customer WHERE customer_id = ?",
                r -> new Customer(r.getString(1)), customerID).stream().findFirst());
    }

    @Override
    public Map<Integer, Integer> returnedQuantities(String receiptNumber) {
        return db.inTransaction(c -> TransactionReader.returnedQuantities(c, receiptNumber, null));
    }

    @Override
    public List<Rental> findOpenRentalsOfCustomer(String customerID) {
        return db.inTransaction(c -> TransactionReader.openRentalsOfCustomer(c, customerID, null));
    }

    @Override
    public Optional<Rental> findOpenRentalOfItem(String serialNumber) {
        return db.inTransaction(c -> TransactionReader.openRentalOfItem(c, serialNumber, null));
    }

    // ---- refunds ----

    @Override
    public void addRefundStatus(String refundID, RefundState state, String reference) {
        addRefundStatus(refundID, state, reference, null, null);
    }

    @Override
    public void addRefundStatus(String refundID, RefundState state, String reference, String approvedBy,
                                String approvalReason) {
        db.inTransaction(c -> {
            List<Integer> last = SqliteDatabase.query(c, "SELECT max(status_no) FROM refund_status WHERE refund_id = ?",
                    r -> r.getInt(1), refundID);
            if (last.isEmpty() || last.get(0) == 0) {
                throw new IllegalArgumentException("Unknown refund " + refundID);
            }
            SqliteDatabase.update(c,
                    "INSERT INTO refund_status (refund_id, status_no, status, reference, changed_at, approved_by, approval_reason)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                    refundID, last.get(0) + 1, state.name(), reference, Instant.now(), approvedBy, approvalReason);
            SqliteDatabase.update(c, "INSERT INTO store_sync_list (kind, record_id, queued_at) VALUES ('REFUND_STATUS', ?, ?)",
                    refundID, Instant.now());
            return null;
        });
    }

    @Override
    public Optional<RefundRecord> findRefund(String transactionID) {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT r.refund_id, r.transaction_id, t.type, r.tender, r.amount_cents, s.status, s.reference FROM refund r"
                        + " JOIN pos_transaction t ON t.transaction_id = r.transaction_id"
                        + " JOIN refund_status s ON s.refund_id = r.refund_id"
                        + " AND s.status_no = (SELECT max(status_no) FROM refund_status WHERE refund_id = r.refund_id)"
                        + " WHERE r.transaction_id = ?",
                r -> new RefundRecord(r.getString("refund_id"), r.getString("transaction_id"), r.getString("type"),
                        TenderType.valueOf(r.getString("tender")), SqliteDatabase.money(r, "amount_cents"),
                        RefundState.valueOf(r.getString("status")), r.getString("reference")),
                transactionID).stream().findFirst());
    }

    @Override
    public List<PendingRefund> findRefundsInState(RefundState state, int limit, int offset) {
        return db.inTransaction(c -> SqliteDatabase.query(c,
                "SELECT r.refund_id, r.transaction_id, t.type, r.amount_cents, s.reference, s.changed_at FROM refund r"
                        + " JOIN pos_transaction t ON t.transaction_id = r.transaction_id"
                        + " JOIN refund_status s ON s.refund_id = r.refund_id"
                        + " AND s.status_no = (SELECT max(status_no) FROM refund_status WHERE refund_id = r.refund_id)"
                        + " WHERE s.status = ? ORDER BY s.changed_at, r.refund_id LIMIT ? OFFSET ?",
                r -> new PendingRefund(r.getString("transaction_id"), r.getString("type"), r.getString("refund_id"),
                        SqliteDatabase.money(r, "amount_cents"), r.getString("reference"), SqliteDatabase.instant(r, "changed_at")),
                state.name(), limit, offset));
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
                            // not the copies of rental returns of other registers, nor the closing of a rental conflict (no receipt)
                            + " WHERE s.register_id = ? AND t.is_complete = 1 AND t.transaction_id LIKE ? AND t.transaction_id NOT LIKE '%-X'"
                            + " ORDER BY t.created_at DESC, t.rowid DESC LIMIT 1",
                    r -> new String[] {r.getString(1), r.getString(2)}, registerID, registerID + "-%");
            return last.isEmpty() ? Optional.<Receipt>empty() : receipt(c, last.get(0)[0], last.get(0)[1]);
        });
    }

    @Override
    public Optional<Receipt> findReceipt(String receiptNumber) {
        return db.inTransaction(c -> {
            List<String> type = SqliteDatabase.query(c, "SELECT type FROM pos_transaction WHERE transaction_id = ? AND is_complete = 1",
                    r -> r.getString(1), receiptNumber);
            return type.isEmpty() ? Optional.<Receipt>empty() : receipt(c, receiptNumber, type.get(0));
        });
    }

    private static Optional<Receipt> receipt(Connection c, String id, String type) throws SQLException {
        return switch (type) {
            case "SALE" -> Optional.of(TransactionReader.readSale(c, id).getReceipt());
            case "RENTAL" -> Optional.of(TransactionReader.readRental(c, id).getReceipt());
            case "RETURN" -> Optional.of(returnReceipt(c, id));
            case "RENTAL_RETURN" -> Optional.of(rentalReturnReceipt(c, id));
            default -> Optional.<Receipt>empty();
        };
    }

    /** The receipt of a saved rental return, with the lines of {@code RentalReturn.receiptLines} (UC5 ext. 11a). */
    private static Receipt rentalReturnReceipt(Connection c, String id) throws SQLException {
        List<Receipt.Line> lines = new ArrayList<>();
        SqliteDatabase.query(c,
                "SELECT rr.rental_transaction_id, rr.days_late, rr.late_fee_cents, rr.amount_kept_cents, rr.refund_total_cents,"
                        + " p.name || ' ' || l.serial_number AS item FROM rental_return_line rr"
                        + " LEFT JOIN rental_line l ON l.transaction_id = rr.rental_transaction_id AND l.line_no = rr.rental_line_no"
                        + " LEFT JOIN item i ON i.serial_number = l.serial_number LEFT JOIN product p ON p.item_id = i.item_id"
                        + " WHERE rr.transaction_id = ?",
                r -> {
                    // the item of a rental of another register is not in this database: its receipt number is printed
                    String item = r.getString("item") == null ? "rental " + r.getString("rental_transaction_id") : r.getString("item");
                    Money refunded = SqliteDatabase.money(r, "refund_total_cents");
                    Money deposit = refunded.plus(SqliteDatabase.money(r, "amount_kept_cents"));
                    lines.add(new Receipt.Line("Deposit " + item, 1, deposit, deposit));
                    int days = r.getInt("days_late");
                    if (days > 0) {
                        Money fee = SqliteDatabase.money(r, "late_fee_cents");
                        lines.add(new Receipt.Line("Late fee, days", days, Money.ofCents(fee.cents() / days), fee));
                    }
                    return lines.add(new Receipt.Line("Deposit refunded", 1, refunded, refunded));
                }, id);
        Payment paid = TransactionReader.readPayment(c, id).orElse(null);
        return SqliteDatabase.query(c,
                "SELECT created_at, subtotal_cents, tax_cents, total_cents, tax_to_correct FROM pos_transaction WHERE transaction_id = ?",
                r -> new Receipt(id, "RENTAL_RETURN", SqliteDatabase.instant(r, "created_at"), lines, SqliteDatabase.money(r, "subtotal_cents"),
                        SqliteDatabase.money(r, "tax_cents"), SqliteDatabase.money(r, "total_cents"), r.getBoolean("tax_to_correct"),
                        paid == null ? null : paid.tender(), paid instanceof CashPayment cash ? cash.getAmountTendered() : null,
                        paid instanceof CashPayment cash ? cash.getChangeDue() : null,
                        paid instanceof CreditCardPayment card ? card.getLast4() : null,
                        paid instanceof CreditCardPayment card ? card.getAuthorizationCode()
                                : paid instanceof CheckPayment check ? check.getAuthorizationCode() : null), id).get(0);
    }

    private static Receipt returnReceipt(Connection c, String id) throws SQLException {
        Object[] head = SqliteDatabase.query(c,
                "SELECT created_at, subtotal_cents, tax_cents, total_cents, tax_to_correct FROM pos_transaction WHERE transaction_id = ?",
                r -> new Object[] {SqliteDatabase.instant(r, "created_at"), SqliteDatabase.money(r, "subtotal_cents"),
                        SqliteDatabase.money(r, "tax_cents"), SqliteDatabase.money(r, "total_cents"), r.getBoolean("tax_to_correct")},
                id).get(0);
        List<Receipt.Line> lines = SqliteDatabase.query(c,
                "SELECT p.name, l.quantity, s.unit_price_cents, l.refund_cents, l.refund_tax_cents FROM return_line l"
                        + " JOIN sale_line s ON s.transaction_id = l.original_transaction_id AND s.line_no = l.original_line_no"
                        + " JOIN product p ON p.item_id = s.item_id WHERE l.transaction_id = ? ORDER BY l.line_no",
                (ResultSet r) -> new Receipt.Line(r.getString("name"), r.getInt("quantity"), SqliteDatabase.money(r, "unit_price_cents"),
                        SqliteDatabase.money(r, "refund_cents").minus(SqliteDatabase.money(r, "refund_tax_cents"))), id);
        String originalNumber = SqliteDatabase.query(c,
                "SELECT original_transaction_id FROM return_line WHERE transaction_id = ? ORDER BY line_no LIMIT 1",
                r -> r.getString(1), id).stream().findFirst().orElse(null);
        TenderType tender = SqliteDatabase.query(c, "SELECT tender FROM refund WHERE transaction_id = ?",
                r -> TenderType.valueOf(r.getString(1)), id).stream().findFirst().orElse(null);
        return new Receipt(id, "RETURN", (Instant) head[0], lines, (Money) head[1], (Money) head[2], (Money) head[3], (Boolean) head[4],
                tender, null, null, null, null, originalNumber);
    }
}
