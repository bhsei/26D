package com.newera.pos.technical.devices;

import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.application.interfaces.ReceiptPrinter;
import com.newera.pos.domain.transactions.Receipt;

import java.util.ArrayList;
import java.util.List;

/**
 * ReceiptPrinterDriver: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * In our project the printer is simulated (DC-01, AD-10): a printed receipt is kept in memory; the state of the
 * printer can be set to NO_PAPER or ERROR to test the fallback of IR-13 (the transaction is saved, reprint later).
 */
public class ReceiptPrinterDriver implements ReceiptPrinter {

    private final List<Receipt> printed = new ArrayList<>();
    private PrinterStatus state = PrinterStatus.READY;

    @Override
    public synchronized PrinterStatus print(Receipt receipt) {
        if (state == PrinterStatus.READY) {
            printed.add(receipt);
        }
        return state;
    }

    /** State of the simulated printer: READY, NO_PAPER or ERROR. */
    public synchronized void setState(PrinterStatus state) {
        this.state = state;
    }

    /** Receipts printed so far, in order (for the tests and the demo). */
    public synchronized List<Receipt> printedReceipts() {
        return List.copyOf(printed);
    }
}
