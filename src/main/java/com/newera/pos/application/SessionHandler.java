package com.newera.pos.application;

import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.Register;
import java.util.List;

/**
 * SessionHandler: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class SessionHandler {

    private Employee pendingCashier;
    private Register register;

    public StartUpResult startUp() {
        throw new UnsupportedOperationException("TODO: SessionHandler.startUp");
    }

    public LoginResult logIn(String employeeID, String pin) {
        throw new UnsupportedOperationException("TODO: SessionHandler.logIn");
    }

    public OpeningResult enterOpeningCash(Money amount) {
        throw new UnsupportedOperationException("TODO: SessionHandler.enterOpeningCash");
    }

    public CloseResult closeSession() {
        throw new UnsupportedOperationException("TODO: SessionHandler.closeSession");
    }

    public ClosingResult enterClosingCash(Money amount) {
        throw new UnsupportedOperationException("TODO: SessionHandler.enterClosingCash");
    }

    public CloseResult confirmCloseSession() {
        throw new UnsupportedOperationException("TODO: SessionHandler.confirmCloseSession");
    }

    public SystemStatus getSystemStatus() {
        throw new UnsupportedOperationException("TODO: SessionHandler.getSystemStatus");
    }

    public List<PendingRefund> listPendingRefunds() {
        throw new UnsupportedOperationException("TODO: SessionHandler.listPendingRefunds");
    }

    public PrinterStatus reprintReceipt(String receiptNumber) {
        throw new UnsupportedOperationException("TODO: SessionHandler.reprintReceipt");
    }

    public PrinterStatus reprintLastReceipt() {
        throw new UnsupportedOperationException("TODO: SessionHandler.reprintLastReceipt");
    }
}
