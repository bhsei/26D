package com.newera.pos.domain.transactions;

import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import java.time.Instant;
import java.util.List;

/**
 * Receipt: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * The content of a receipt (FR-71): number, date, lines, subtotal, tax, total, tender, change for cash, last 4
 * digits for a card. A return receipt also shows the receipt number of the original sale (FR-29). It never has
 * the full card number (NFR-11). The printer is behind ReceiptPrinter (IR-13).
 */
public class Receipt {

    private String number;
    private Instant printedAt;
    private String type;
    private Instant dateTime;
    private List<Line> lines = List.of();
    private Money subtotal;
    private Money tax;
    private Money total;
    private boolean taxToBeCorrected;
    private TenderType tender;
    private Money amountTendered;
    private Money changeDue;
    private String last4;
    private String authorizationCode;
    private String originalReceiptNumber;

    /** One printed line: description, quantity, unit price and line subtotal. */
    public record Line(String description, int quantity, Money unitPrice, Money subtotal) { }

    /** An empty receipt (used by the tests of the printer). */
    public Receipt() {
    }

    public Receipt(String number, String type, Instant dateTime, List<Line> lines, Money subtotal, Money tax,
                   Money total, boolean taxToBeCorrected, TenderType tender, Money amountTendered,
                   Money changeDue, String last4, String authorizationCode) {
        this(number, type, dateTime, lines, subtotal, tax, total, taxToBeCorrected, tender, amountTendered, changeDue,
                last4, authorizationCode, null);
    }

    /** The receipt of a return: {@code originalReceiptNumber} is the receipt number of the sale (FR-29). */
    public Receipt(String number, String type, Instant dateTime, List<Line> lines, Money subtotal, Money tax,
                   Money total, boolean taxToBeCorrected, TenderType tender, Money amountTendered,
                   Money changeDue, String last4, String authorizationCode, String originalReceiptNumber) {
        this.number = number;
        this.type = type;
        this.dateTime = dateTime;
        this.lines = List.copyOf(lines);
        this.subtotal = subtotal;
        this.tax = tax;
        this.total = total;
        this.taxToBeCorrected = taxToBeCorrected;
        this.tender = tender;
        this.amountTendered = amountTendered;
        this.changeDue = changeDue;
        this.last4 = last4;
        this.authorizationCode = authorizationCode;
        this.originalReceiptNumber = originalReceiptNumber;
    }

    public String getNumber() {
        return number;
    }

    public Instant getPrintedAt() {
        return printedAt;
    }

    public void setPrintedAt(Instant printedAt) {
        this.printedAt = printedAt;
    }

    public String getType() {
        return type;
    }

    public Instant getDateTime() {
        return dateTime;
    }

    public List<Line> getLines() {
        return lines;
    }

    public Money getSubtotal() {
        return subtotal;
    }

    public Money getTax() {
        return tax;
    }

    public Money getTotal() {
        return total;
    }

    public boolean isTaxToBeCorrected() {
        return taxToBeCorrected;
    }

    public TenderType getTender() {
        return tender;
    }

    public Money getAmountTendered() {
        return amountTendered;
    }

    public Money getChangeDue() {
        return changeDue;
    }

    public String getLast4() {
        return last4;
    }

    public String getAuthorizationCode() {
        return authorizationCode;
    }

    /** The receipt number of the original sale on a return receipt (FR-29); null on every other receipt. */
    public String getOriginalReceiptNumber() {
        return originalReceiptNumber;
    }
}
