package com.newera.pos.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.newera.pos.application.ClosingResult;
import com.newera.pos.application.CloseResult;
import com.newera.pos.application.LoginResult;
import com.newera.pos.application.OpeningResult;
import com.newera.pos.application.SessionHandler;
import com.newera.pos.application.StartUpResult;
import com.newera.pos.application.interfaces.PrinterStatus;
import com.newera.pos.domain.payments.RefundState;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

/**
 * SessionController: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * One method for each operation of its handler (system_interfaces.md §3): it checks the format of the
 * request, calls the handler and turns the result into the HTTP answer; no business logic (AD-01).
 * The routes of the cashier session (§3.1), the status of the systems and the pending refunds (§3.8) and the reprint of a
 * receipt (§3.2). The PIN of the login is only passed to the handler: it is never logged or returned (NFR-07).
 */
public class SessionController {

    private final SessionHandler handler;
    private final Supplier<StartUpResult> startUpResult;

    /**
     * @param startUpResult the result of the start-up that the POS program ran when it started (Contract 16): the route
     *                      only gives it to the login screen, it never runs the start-up again
     */
    public SessionController(SessionHandler handler, Supplier<StartUpResult> startUpResult) {
        this.handler = handler;
        this.startUpResult = startUpResult;
    }

    /** Adds the routes of this controller (system_interfaces.md §3.1, §3.8). */
    public void addRoutes(Javalin app) {
        app.post("/api/startup", this::startUp);
        app.post("/api/sessions", this::logIn);
        app.put("/api/sessions/current/opening-cash", this::enterOpeningCash);
        app.post("/api/sessions/current/close", this::closeSession);
        app.put("/api/sessions/current/closing-cash", this::enterClosingCash);
        app.post("/api/sessions/current/confirm-close", this::confirmCloseSession);
        app.get("/api/status", this::getSystemStatus);
        app.get("/api/refunds", this::listPendingRefunds);
        app.post("/api/receipts/last/print", this::reprintLastReceipt);
        app.post("/api/receipts/{receiptNumber}/print", this::reprintReceipt);
    }

    /** Contract 16: the result of the start-up; ERROR (2a) means that there is no login (503). */
    void startUp(Context ctx) {
        StartUpResult result = startUpResult.get();
        if (result == null || result.status() == StartUpResult.Status.ERROR) {
            throw new ApiException(503, "START_UP_FAILED",
                    "The product catalog or the stored data are not available");
        }
        ctx.json(result);
    }

    /** Contract 17: 201 with the cashier name; 403 not accepted (6a, 6b); 503 HR System not available (6c). */
    void logIn(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        LoginResult result = handler.logIn(ApiJson.text(body, "employeeID"), ApiJson.text(body, "pin"));
        if (result.status() == LoginResult.Status.REFUSED) {
            if (result.reason() == LoginResult.Reason.REJECTED) {
                throw new ApiException(403, "LOGIN_REFUSED", "Employee ID or PIN not valid");
            }
            throw new ApiException(503, "HR_SYSTEM_NOT_AVAILABLE", "HR System not available");
        }
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("cashierName", result.cashierName());
        answer.put("openingCashRequired", true);
        if (result.localListUsed()) {                       // 6c: the warning of the screen, with the age of the list
            answer.put("localListUsed", true);
            answer.put("localListUpdatedAt", result.lastUpdate());
        }
        ctx.status(201).json(answer);
    }

    /** Contract 18: the session ID; 400 the amount is not valid (8a); 409 no login or a session is already open. */
    void enterOpeningCash(Context ctx) {
        OpeningResult result = handler.enterOpeningCash(ApiJson.money(ApiJson.body(ctx), "amount"));
        switch (result.status()) {
            case OK -> ctx.json(Map.of("sessionID", result.sessionID()));
            case INVALID_AMOUNT -> throw ApiException.invalid("The opening cash cannot be negative");
            case NOT_LOGGED_IN -> throw ApiException.conflict("NOT_LOGGED_IN", "No cashier has logged in");
            case SESSION_ALREADY_OPEN -> throw ApiException.conflict("SESSION_ALREADY_OPEN", "A session is already open");
        }
    }

    /** Contract 19: the drawer opens for the count; 409 a transaction is still open (2a). */
    void closeSession(Context ctx) {
        CloseResult result = handler.closeSession();
        switch (result.status()) {
            case OK -> ctx.json(Map.of("drawerStatus", result.drawerStatus()));
            case REFUSED -> throw ApiException.conflict("TRANSACTION_OPEN",
                    "A sale, return, rental or rental return is still open");
            default -> throw ApiException.conflict("NO_SESSION", "There is no open session");
        }
    }

    /** Contract 20: expected cash and difference; 400 the amount is not valid (3a). */
    void enterClosingCash(Context ctx) {
        ClosingResult result = handler.enterClosingCash(ApiJson.money(ApiJson.body(ctx), "amount"));
        switch (result.status()) {
            case OK -> {
                Map<String, Object> answer = new LinkedHashMap<>();
                answer.put("expectedCash", result.expected());
                answer.put("difference", result.difference());
                ctx.json(answer);
            }
            case INVALID_AMOUNT -> throw ApiException.invalid("The closing cash cannot be negative");
            case NO_SESSION -> throw ApiException.conflict("NO_SESSION", "There is no open session");
        }
    }

    /** Contract 21: the session is closed; {@code toReview} when the difference is larger than 5.00 (4b). */
    void confirmCloseSession(Context ctx) {
        CloseResult result = handler.confirmCloseSession();
        switch (result.status()) {
            case OK -> ctx.json(Map.of("toReview", result.toReview()));
            case NO_CLOSING_CASH -> throw ApiException.conflict("NO_CLOSING_CASH", "The closing cash has not been counted");
            default -> throw ApiException.conflict("NO_SESSION", "There is no open session");
        }
    }

    /** NFR-15: the last call to each external system; it calls no system. */
    void getSystemStatus(Context ctx) {
        ctx.json(handler.getSystemStatus());
    }

    /** FR-77: the card refunds of this register that are PENDING (default) or NEEDS_APPROVAL; another status is a 400. */
    void listPendingRefunds(Context ctx) {
        String status = ctx.queryParam("status");
        RefundState state;
        if (status == null || status.equals("PENDING")) {
            state = RefundState.PENDING;
        } else if (status.equals("NEEDS_APPROVAL")) {
            state = RefundState.NEEDS_APPROVAL;
        } else {
            throw ApiException.invalid("Only the status PENDING or NEEDS_APPROVAL can be listed");
        }
        // §3.8: kind, id (the transaction ID of the return or rental return), status, date and amount
        ctx.json(Map.of("refunds", handler.listPendingRefunds(state, number(ctx, "limit", 20), number(ctx, "offset", 0)).stream()
                .map(r -> Map.of("kind", r.kind(), "id", r.transactionID(), "refundID", r.refundID(), "status", state.name(),
                        "amount", r.amount(), "date", r.since())).toList()));
    }

    /** FR-17: prints the receipt again; 404 when this register has no such receipt. */
    void reprintReceipt(Context ctx) {
        try {
            answerPrinter(ctx, handler.reprintReceipt(ctx.pathParam("receiptNumber")));
        } catch (NoSuchElementException e) {
            throw ApiException.notFound("RECEIPT_NOT_FOUND", e.getMessage());
        }
    }

    /** FR-17: prints the last receipt again; 404 when there is none yet. */
    void reprintLastReceipt(Context ctx) {
        try {
            answerPrinter(ctx, handler.reprintLastReceipt());
        } catch (NoSuchElementException e) {
            throw ApiException.notFound("RECEIPT_NOT_FOUND", e.getMessage());
        }
    }

    /** The printer status is a business result (the transaction is saved), so it is always a 200 (IR-13). */
    private static void answerPrinter(Context ctx, PrinterStatus status) {
        ctx.json(Map.of("printerStatus", status));
    }

    private static int number(Context ctx, String name, int fallback) {
        String text = ctx.queryParam(name);
        if (text == null || text.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw ApiException.invalid("The parameter " + name + " must be a whole number");
        }
    }
}
