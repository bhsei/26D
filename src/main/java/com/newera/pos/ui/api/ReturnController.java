package com.newera.pos.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.newera.pos.application.ConfirmResult;
import com.newera.pos.application.interfaces.RefundRecord;
import com.newera.pos.application.ReturnHandler;
import com.newera.pos.application.ReturnLineResult;
import com.newera.pos.application.SaleView;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.RefundOutcome;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * ReturnController: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * One method for each operation of its handler (system_interfaces.md §3.3): it checks the format of the
 * request, calls the handler and turns the result into the HTTP answer; no business logic (AD-01).
 * The handler belongs to the open cashier session, so the controller gets it from a supplier (PosApplication):
 * call {@code handler.get()} in each route; without an open session it answers 409.
 */
public class ReturnController {

    private final Supplier<ReturnHandler> handler;

    public ReturnController(Supplier<ReturnHandler> handler) {
        this.handler = handler;
    }

    /** Adds the routes of this controller (system_interfaces.md §3.3). */
    public void addRoutes(Javalin app) {
        app.post("/api/returns", this::makeNewReturn);
        app.put("/api/returns/{id}/sale", this::findSale);
        app.post("/api/returns/{id}/lines", this::enterReturnItem);
        app.delete("/api/returns/{id}/lines/{lineNumber}", this::removeReturnItem);
        app.post("/api/returns/{id}/confirm", this::confirmReturn);
        app.get("/api/returns/{id}/refund", this::getRefund);
        app.post("/api/returns/{id}/cash-approval", this::approveCashRefund);
        app.post("/api/returns/{id}/refund-status", this::checkRefundStatus);
        app.delete("/api/returns/{id}", this::cancelReturn);
    }

    /** Contract 5: 201 with the return ID. */
    void makeNewReturn(Context ctx) {
        String id = handler.get().makeNewReturn();
        ctx.status(201).json(Map.of("returnID", id));
    }

    /** Contract 6: the lines of the sale and the tender; 404 no sale; 409 older than 30 days or not available. */
    void findSale(Context ctx) {
        ReturnHandler h = returnOf(ctx);
        String receiptNumber = ApiJson.text(ApiJson.body(ctx), "receiptNumber");
        SaleView view = h.findSale(receiptNumber);
        switch (view.status()) {
            case NOT_FOUND -> throw ApiException.notFound("SALE_NOT_FOUND", "No sale with this receipt number");
            case TOO_OLD -> throw ApiException.conflict("SALE_TOO_OLD", "The sale is older than 30 days");
            case SALE_NOT_AVAILABLE -> throw ApiException.conflict("SALE_NOT_AVAILABLE",
                    "Store database not available, try again later");
            case FOUND -> ctx.json(view);
        }
    }

    /** Contract 7: 201 with the line; 409 when the item is not in the sale or the quantity is too large. */
    void enterReturnItem(Context ctx) {
        ReturnHandler h = returnOf(ctx);
        JsonNode body = ApiJson.body(ctx);
        ReturnLineResult result = h.enterReturnItem(ApiJson.text(body, "itemID"), ApiJson.wholeNumber(body, "quantity"),
                condition(ApiJson.text(body, "condition")));
        switch (result.status()) {
            case NOT_IN_SALE -> throw ApiException.conflict("NOT_IN_SALE", "This item is not in the sale");
            case QUANTITY_TOO_LARGE -> throw ApiException.conflict("QUANTITY_TOO_LARGE",
                    "Only " + result.quantityLeft() + " can still be returned");
            case ADDED -> ctx.status(201).json(result);
        }
    }

    /** Contract 37: the new refund total. */
    void removeReturnItem(Context ctx) {
        ReturnHandler h = returnOf(ctx);
        int lineNumber;
        try {
            lineNumber = Integer.parseInt(ctx.pathParam("lineNumber"));
        } catch (NumberFormatException e) {
            throw ApiException.invalid("The line number is not a number");
        }
        ctx.json(Map.of("refundTotal", h.removeReturnItem(lineNumber)));
    }

    /** Contract 8: the refund state of §3.7 and, when the return is complete, its receipt number; 409 without line. */
    void confirmReturn(Context ctx) {
        ConfirmResult result = returnOf(ctx).confirmReturn();
        if (result.status() == ConfirmResult.Status.NO_LINES) {
            throw ApiException.conflict("NO_LINES", "Enter an item");
        }
        ctx.json(confirmAnswer(result));
    }

    /** The answer of confirmReturn and approveCashRefund: the refund state and, once saved, the receipt. */
    private static Map<String, Object> confirmAnswer(ConfirmResult result) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (result.refund() != null) {
            body.put("refund", result.refund());
        }
        if (result.reason() != null) {
            body.put("reason", result.reason());
        }
        if (result.isSaved()) {
            body.put("receiptNumber", result.receiptNumber());
            if (result.printerStatus() != null) {
                body.put("printerStatus", result.printerStatus());
            }
            if (result.drawerStatus() != null) {
                body.put("drawerStatus", result.drawerStatus());
            }
        }
        return body;
    }

    /**
     * Contract 9: refund paid in cash with the receipt number. 403 when the store manager is not approved; 409 when the
     * refund does not wait for approval. It also serves a return that is already saved (a PENDING card refund that
     * then failed), so the ID of the path is not checked against the one in progress.
     */
    void approveCashRefund(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        ApiJson.Manager manager = ApiJson.manager(body);
        ConfirmResult result = handler.get().approveCashRefund(ctx.pathParam("id"), manager.employeeID(), manager.pin(),
                ApiJson.text(body, "reason"));
        if (result.status() == ConfirmResult.Status.NOT_APPROVED) {
            throw ApiException.notApproved();
        }
        ctx.json(confirmAnswer(result));
    }

    /**
     * §3.8, pending refund mode of S-07: the saved refund of a return with its current state, amount and tender;
     * 404 when the return has no saved refund (a return that is still in progress has none).
     */
    void getRefund(Context ctx) {
        RefundRecord refund = handler.get().findRefund(ctx.pathParam("id")).orElseThrow(
                () -> ApiException.notFound("REFUND_NOT_FOUND", "No saved refund for " + ctx.pathParam("id")));
        ctx.json(refundAnswer(refund));
    }

    private static Map<String, Object> refundAnswer(RefundRecord refund) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("refund", refund.state());
        body.put("amount", refund.amount());
        body.put("tender", refund.tender());
        return body;
    }

    /** 9b2b: CARD_REFUNDED, NEEDS_APPROVAL or still PENDING (§3.7), for a return that is saved. */
    void checkRefundStatus(Context ctx) {
        RefundOutcome outcome = handler.get().checkRefundStatus(ctx.pathParam("id"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("refund", outcome.state());
        if (outcome.reason() != null) {
            body.put("reason", outcome.reason());
        }
        ctx.json(body);
    }

    /** Contract 36: the return and its lines are discarded; stock, sale and refund do not change (FR-24). */
    void cancelReturn(Context ctx) {
        returnOf(ctx).cancelReturn();
        ctx.status(204);
    }

    private static ItemCondition condition(String text) {
        if (!text.equals("RESELLABLE") && !text.equals("NOT_RESELLABLE")) {
            throw ApiException.invalid("The condition is RESELLABLE or NOT_RESELLABLE");
        }
        return ItemCondition.valueOf(text);
    }

    /** The handler, when the return of the path is the one in progress; otherwise 404. */
    private ReturnHandler returnOf(Context ctx) {
        ReturnHandler h = handler.get();
        String id = ctx.pathParam("id");
        if (h.currentReturn().filter(r -> r.transactionID().equals(id)).isEmpty()) {
            throw ApiException.notFound("RETURN_NOT_FOUND", "No return " + id + " in progress");
        }
        return h;
    }
}
