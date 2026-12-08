package com.newera.pos.technical.devices;

import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.domain.transactions.Receipt;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReceiptPrinterDriverTest {

    private final ReceiptPrinterDriver printer = new ReceiptPrinterDriver();

    @Test
    void printsWhenReady() {
        Receipt receipt = new Receipt();

        assertEquals(PrinterStatus.READY, printer.print(receipt));
        assertEquals(List.of(receipt), printer.printedReceipts());
    }

    @Test
    void answersNoPaperOrErrorAndPrintsNothing() {
        printer.setState(PrinterStatus.NO_PAPER);
        assertEquals(PrinterStatus.NO_PAPER, printer.print(new Receipt()));

        printer.setState(PrinterStatus.ERROR);
        assertEquals(PrinterStatus.ERROR, printer.print(new Receipt()));

        assertTrue(printer.printedReceipts().isEmpty());
    }

    @Test
    void printsAgainWhenThePaperIsBack() {
        printer.setState(PrinterStatus.NO_PAPER);
        printer.print(new Receipt());
        printer.setState(PrinterStatus.READY);

        assertEquals(PrinterStatus.READY, printer.print(new Receipt()));
        assertEquals(1, printer.printedReceipts().size());
    }
}
