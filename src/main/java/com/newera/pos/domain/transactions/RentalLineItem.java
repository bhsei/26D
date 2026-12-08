package com.newera.pos.domain.transactions;

import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.shared.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

/**
 * RentalLineItem: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * One rented item. Fee = fee per day x days, due date = rental date + days (BR-15); the deposit is not taxed (BR-10).
 */
public class RentalLineItem {

    /** BR-15: the allowed rental periods in days. */
    public static final Set<Integer> ALLOWED_PERIODS = Set.of(1, 3, 7);

    private final Item item;
    private final LocalDate rentalDate;
    private final Money feePerDay;
    private int rentalPeriodDays;
    private Money rentalFee = Money.ZERO;
    private LocalDate dueDate;
    private final Money deposit;
    private boolean closed;
    private final String rentalTransactionID;
    private final int lineNumber;

    public RentalLineItem(Item item, LocalDate rentalDate) {
        this(item, rentalDate, null, 0);
    }

    /** A line of a rental: the rental creates it with its transaction ID and the number of the line (from 1). */
    public RentalLineItem(Item item, LocalDate rentalDate, String rentalTransactionID, int lineNumber) {
        this.rentalTransactionID = rentalTransactionID;
        this.lineNumber = lineNumber;
        this.item = item;
        this.rentalDate = rentalDate;
        RentalData data = item.description().rentalData();
        this.feePerDay = data.feePerDay();
        this.deposit = data.deposit();
    }

    /** Chooses the period; a period that is not 1, 3 or 7 days gives invalid terms and changes nothing. */
    public LineTerms setPeriod(int days) {
        if (!ALLOWED_PERIODS.contains(days)) {
            return LineTerms.invalid();
        }
        rentalPeriodDays = days;
        rentalFee = feePerDay.times(BigDecimal.valueOf(days));
        dueDate = rentalDate.plusDays(days);
        return new LineTerms(true, days, rentalFee, dueDate, deposit);
    }

    public boolean hasPeriod() {
        return rentalPeriodDays > 0;
    }

    public int rentalPeriodDays() {
        return rentalPeriodDays;
    }

    public Money rentalFee() {
        return rentalFee;
    }

    /** An open line is overdue when its due date is before today. */
    public boolean isOverdue(LocalDate today) {
        return !closed && dueDate != null && dueDate.isBefore(today);
    }

    public LocalDate dueDate() {
        return dueDate;
    }

    public Money feePerDay() {
        return feePerDay;
    }

    public Money deposit() {
        return deposit;
    }

    public Item item() {
        return item;
    }

    /** The transaction ID of the rental this line belongs to (rental_return_line.rental_transaction_id). */
    public String rentalTransactionID() {
        return rentalTransactionID;
    }

    /** The number of the line in its rental, from 1 (rental_return_line.rental_line_no). */
    public int lineNumber() {
        return lineNumber;
    }

    public boolean isClosed() {
        return closed;
    }

    public void close() {
        closed = true;
    }
}
