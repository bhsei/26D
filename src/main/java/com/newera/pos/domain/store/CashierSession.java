package com.newera.pos.domain.store;

import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.RentalReturn;
import com.newera.pos.domain.transactions.Return;
import com.newera.pos.domain.transactions.Sale;
import com.newera.pos.domain.transactions.Transaction;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * CashierSession: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * The work of one cashier on one register, from the opening cash to the closing count (UC4, DR-09).
 * Contracts 18 (opened by Register.openSession), 19, 20, 21 and 29 are implemented here and in SessionHandler.
 *
 * <p>The transactions of the session are kept in {@link #transactions}: the createXxx methods of the use
 * cases (UC1, UC2, UC3, UC5) call {@link #addTransaction(Transaction)}; a cancelled transaction is removed with
 * {@link #removeTransaction(Transaction)} (contracts 33 to 36).
 */
public class CashierSession {

    /** The review limit of BR-17: a difference LARGER than 5.00 (500 cents) must be reviewed. */
    static final long REVIEW_LIMIT_CENTS = 500;

    private String sessionID;
    private Employee cashier;
    private Instant startTime;
    private Instant endTime;
    private Money openingCash;
    private Money closingCash;
    private Money difference;
    private boolean toReview;
    private boolean isInterrupted;
    private Employee reviewedBy;
    private Instant reviewedAt;
    private String reviewReason;
    private final List<Transaction> transactions = new ArrayList<>();

    /** For the fakes of the tests of the other use cases and for the repositories (they fill the fields). */
    protected CashierSession() {
    }

    /** Contract 18: a new open session (endTime not set) for this cashier, with the opening cash. */
    public CashierSession(String sessionID, Employee cashier, Instant startTime, Money openingCash) {
        this.sessionID = sessionID;
        this.cashier = cashier;
        this.startTime = startTime;
        this.openingCash = openingCash;
    }

    // ---- getters (the repositories and the handlers read the state of the session) ----

    public String getSessionID() {
        return sessionID;
    }

    public Employee getCashier() {
        return cashier;
    }

    public Instant getStartTime() {
        return startTime;
    }

    /** Null while the session is open. */
    public Instant getEndTime() {
        return endTime;
    }

    public Money getOpeningCash() {
        return openingCash;
    }

    /** Null until the closing count was entered (Contract 20). */
    public Money getClosingCash() {
        return closingCash;
    }

    /** Null until the closing count was entered (Contract 20). */
    public Money getDifference() {
        return difference;
    }

    public boolean isToReview() {
        return toReview;
    }

    public boolean isInterrupted() {
        return isInterrupted;
    }

    public Employee getReviewedBy() {
        return reviewedBy;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewReason() {
        return reviewReason;
    }

    /** The session is open until it has an end time (a closed or an interrupted session has one). */
    public boolean isOpen() {
        return endTime == null;
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    // ---- transactions of the session (the create methods are written by the owners of UC1, UC2, UC3, UC5) ----

    /** Contract 1 (Creator): a new sale of this session; the session knows it until it is cancelled. */
    public Sale createSale(String id) {
        Sale sale = new Sale(id, Instant.now());
        addTransaction(sale);
        return sale;
    }

    /** Contract 5: a new return linked to this session (UC2). */
    public Return createReturn(String id) {
        Return r = new Return(id);
        addTransaction(r);
        return r;
    }

    public Rental createRental(String id) {
        return createRental(id, Instant.now());
    }

    /** Contract 10: a new rental of this session at the time of the handler's clock (the rental date of its lines). */
    public Rental createRental(String id, Instant now) {
        Rental rental = new Rental(id, now);
        addTransaction(rental);
        return rental;
    }

    /** Contract 22 (Creator): a new rental return of this session. */
    public RentalReturn createRentalReturn(String id) {
        return createRentalReturn(id, Instant.now());
    }

    /** Contract 22: a new rental return of this session at the time of the handler's clock. */
    public RentalReturn createRentalReturn(String id, Instant now) {
        RentalReturn rr = new RentalReturn(id, now);
        addTransaction(rr);
        return rr;
    }

    /** The session knows the transaction (DCD: CashierSession "1" --> "*" Transaction). */
    public void addTransaction(Transaction t) {
        transactions.add(t);
    }

    /** A cancelled transaction is not part of the session (it was never saved). */
    public void removeTransaction(Transaction t) {
        transactions.remove(t);
    }

    /** Contract 19, FR-60: true while a sale, return, rental or rental return of the session is not complete. */
    public boolean hasOpenTransaction() {
        for (Transaction t : transactions) {
            if (!t.isComplete()) {
                return true;
            }
        }
        return false;
    }

    // ---- closing count (Contracts 20 and 21) ----

    /**
     * Contract 20: records the counted cash (a value entered before is replaced) and calculates the difference
     * with the expected cash. The handler has already refused an amount that is not valid (3a).
     */
    public CashCount recordClosingCash(Money amount) {
        this.closingCash = amount;
        Money expected = expectedCash();
        this.difference = amount.minus(expected);
        return new CashCount(expected, difference);
    }

    /** Opening cash + cash received - cash refunded, over all transactions of the session (FR-62). */
    public Money expectedCash() {
        Money expected = openingCash;
        for (Transaction t : transactions) {
            expected = expected.plus(t.cashReceived()).minus(t.cashRefunded());
        }
        return expected;
    }

    /**
     * Contract 21: closes the session. It needs the closing count (the handler checks it first).
     *
     * @return true when the session must be reviewed: |difference| is larger than 5.00 (BR-17)
     * @throws IllegalStateException when the closing cash was not entered
     */
    public boolean close(Instant now) {
        if (closingCash == null) {
            throw new IllegalStateException("closing cash was not entered");
        }
        this.endTime = now;
        this.toReview = Math.abs(difference.cents()) > REVIEW_LIMIT_CENTS;
        return toReview;
    }

    /** Contract 16, FR-63: a session left open by a failure ends at the restart, without closing cash. */
    public void interrupt(Instant restartTime) {
        this.endTime = restartTime;
        this.isInterrupted = true;
    }

    /**
     * Contract 29: the store manager reviewed the session. The review flag is cleared and the review is recorded.
     *
     * @throws IllegalStateException when the session is not to review (another store manager was faster)
     */
    public void markReviewed(Employee manager, String reason, Instant now) {
        if (!toReview) {
            throw new IllegalStateException("the session is not to review");
        }
        this.toReview = false;
        this.reviewedBy = manager;
        this.reviewReason = reason;
        this.reviewedAt = now;
    }
}
