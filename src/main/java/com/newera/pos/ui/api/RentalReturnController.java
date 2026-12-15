package com.newera.pos.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.newera.pos.application.ConditionResult;
import com.newera.pos.application.ConfirmResult;
import com.newera.pos.application.interfaces.RefundRecord;
import com.newera.pos.application.DamageResult;
import com.newera.pos.application.FindRentalResult;
import com.newera.pos.application.OpenRentalsResult;
import com.newera.pos.application.RentalReturnHandler;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.RefundOutcome;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * RentalReturnController: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * One method for each operation of its handler (system_interfaces.md §3): it checks the format of the
 * request, calls the handler and turns the result into the HTTP answer; no business logic (AD-01).
 * The handler belongs to the open cashier session, so the controller gets it from a supplier (PosApplication);
 * without an open session the supplier answers 409.
 */
public class RentalReturnController {

    private final Supplier<RentalReturnHandler> handler;

    public RentalReturnController(Supplier<RentalReturnHandler> handler) {
        this.handler = handler;
    }

    /** Adds the routes of this controller (system_interfaces.md §3.5). */
    public void addRoutes(Javalin app) {
        app.post("/api/rental-returns", this::makeNewRentalReturn);
        app.put("/api/rental-returns/{id}/rental", this::findRental);
        app.get("/api/rentals", this::findRentalsOfCustomer);
        app.put("/api/rental-returns/{id}/selected-rental", this::selectRental);
        app.put("/api/rental-returns/{id}/condition", this::recordCondition);
        app.post("/api/rental-returns/{id}/damage-confirmation", this::confirmDamage);
        app.post("/api/rental-returns/{id}/payment", this::makePayment);
        app.post("/api/rental-returns/{id}/confirm", this::confirmRentalReturn);
        app.get("/api/rental-returns/{id}/refund", this::getRefund);
        app.post("/api/rental-returns/{id}/cash-approval", this::approveCashRefund);
        app.post("/api/rental-returns/{id}/refund-status", this::checkRefundStatus);
        app.delete("/api/rental-returns/{id}", this::cancelRentalReturn);
    }

    /** Contract 22: 201 with the rental return ID. */
    void makeNewRentalReturn(Context ctx) {
        String id = handler.get().makeNewRentalReturn();
        ctx.status(201).json(Map.of("rentalReturnID", id));
    }

    /** Contract 23: the code is the serial number of the item or the rental receipt number. */
    void findRental(Context ctx) {
        RentalReturnHandler h = rentalReturnOf(ctx);
        String code = ApiJson.text(ApiJson.body(ctx), "code");
        ctx.json(rentalData(h.findRental(code)));
    }

    /**
     * Contract 24 (5b): {@code GET /api/rentals?customerID=...&open=true}, for the rental return in progress.
     * 404 unknown customer; 409 when the store database is not available, with the rentals of this register.
     */
    void findRentalsOfCustomer(Context ctx) {
        String customerID = ctx.queryParam("customerID");
        if (customerID == null || customerID.isBlank()) {
            throw ApiException.invalid("The parameter customerID is missing");
        }
        OpenRentalsResult result = handler.get().findRentalsOfCustomer(customerID.trim());
        switch (result.status()) {
            case CUSTOMER_NOT_FOUND -> throw ApiException.notFound("CUSTOMER_NOT_FOUND", "Customer not found");
            case STORE_NOT_AVAILABLE -> {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("error", "STORE_NOT_AVAILABLE");
                body.put("message", "Store database not available: only the rentals of this register are listed");
                body.put("rentals", result.rentals());
                ctx.status(409).json(body);
            }
            case FOUND -> ctx.json(Map.of("rentals", result.rentals()));
        }
    }

    /** Contract 25 (5b): as findRental; 409 when the rental is not one of the open rentals of the customer. */
    void selectRental(Context ctx) {
        RentalReturnHandler h = rentalReturnOf(ctx);
        String rentalID = ApiJson.text(ApiJson.body(ctx), "rentalID");
        ctx.json(rentalData(h.selectRental(rentalID)));
    }

    /** Contract 26: the late fee, its tax and the refund, or the amount still due (7b); damaged: a store manager. */
    void recordCondition(Context ctx) {
        RentalReturnHandler h = rentalReturnOf(ctx);
        JsonNode body = ApiJson.body(ctx);
        ItemCondition condition = condition(ApiJson.text(body, "condition"));
        ConditionResult result = h.recordCondition(condition, ApiJson.optionalText(body, "damageNote"));
        ctx.json(result);
    }

    /** Contract 27: 403 when the store manager is not approved. */
    void confirmDamage(Context ctx) {
        RentalReturnHandler h = rentalReturnOf(ctx);
        ApiJson.Manager manager = ApiJson.manager(ApiJson.body(ctx));
        DamageResult result = h.confirmDamage(manager.employeeID(), manager.pin());
        if (result.status() == DamageResult.Status.NOT_APPROVED) {
            throw ApiException.notApproved();
        }
        ctx.json(result);
    }

    /** Contract 4 in 7b: only the amount still due; 409 when nothing is due. */
    void makePayment(Context ctx) {
        RentalReturnHandler h = rentalReturnOf(ctx);
        JsonNode body = ApiJson.body(ctx);
        ctx.json(PaymentAnswer.of(h.makePayment(ApiJson.money(body, "amount"),
                PaymentAnswer.tender(ApiJson.text(body, "tenderType")))));
    }

    /** Contract 28: the refund state of §3.7 and, when the rental return is complete, its receipt number. */
    void confirmRentalReturn(Context ctx) {
        ctx.json(confirmAnswer(rentalReturnOf(ctx).confirmRentalReturn()));
    }

    /** The answer of confirmRentalReturn and approveCashRefund: the refund state and, once saved, the receipt. */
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
     * Contract 9 for UC5 (9b2a, 9c): refund paid in cash with the receipt number. 403 when the store manager is not
     * approved; 409 when the refund does not wait for approval. It also serves a rental return that is already saved
     * (a PENDING card refund that then failed), so the ID of the path is not checked against the one in progress.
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

    /** 9b2b: CARD_REFUNDED, NEEDS_APPROVAL or still PENDING (§3.7), for a rental return that is saved. */
    void checkRefundStatus(Context ctx) {
        RefundOutcome outcome = handler.get().checkRefundStatus(ctx.pathParam("id"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("refund", outcome.state());
        if (outcome.reason() != null) {
            body.put("reason", outcome.reason());
        }
        ctx.json(body);
    }

    /**
     * §3.8, pending refund mode of S-09: the saved refund of a rental return with its current state, amount and tender;
     * 404 when the rental return has no saved refund (a rental return that is still in progress has none).
     */
    void getRefund(Context ctx) {
        RefundRecord refund = handler.get().findRefund(ctx.pathParam("id")).orElseThrow(
                () -> ApiException.notFound("REFUND_NOT_FOUND", "No saved refund for the rental return " + ctx.pathParam("id")));
        ctx.json(refundAnswer(refund));
    }

    private static Map<String, Object> refundAnswer(RefundRecord refund) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("refund", refund.state());
        body.put("amount", refund.amount());
        body.put("tender", refund.tender());
        return body;
    }

    /** Contract 35: the rental and the item do not change (8a). */
    void cancelRentalReturn(Context ctx) {
        rentalReturnOf(ctx).cancelRentalReturn();
        ctx.status(204);
    }

    /** The answer of findRental and selectRental (dsd_uc5_find_rental). */
    private static Object rentalData(FindRentalResult result) {
        return switch (result.status()) {
            case FOUND -> result.rental();
            case NO_OPEN_RENTAL -> throw ApiException.notFound("NO_OPEN_RENTAL", "No open rental for this item");
            case SERIAL_NUMBER_NEEDED -> throw ApiException.conflict("SERIAL_NUMBER_NEEDED",
                    "Several items of this rental are still out: scan the item");
            case RENTAL_NOT_AVAILABLE -> throw ApiException.conflict("RENTAL_NOT_AVAILABLE",
                    "Store database not available, try again later");
            case RENTAL_NOT_OPEN -> throw ApiException.conflict("RENTAL_NOT_OPEN", "The rental is not open");
        };
    }

    private static ItemCondition condition(String text) {
        if (!text.equals("UNDAMAGED") && !text.equals("DAMAGED")) {
            throw ApiException.invalid("The condition is UNDAMAGED or DAMAGED");
        }
        return ItemCondition.valueOf(text);
    }

    /** The handler, when the rental return of the path is the one in progress; otherwise 404. */
    private RentalReturnHandler rentalReturnOf(Context ctx) {
        RentalReturnHandler h = handler.get();
        String id = ctx.pathParam("id");
        if (h.currentRentalReturn().filter(r -> r.transactionID().equals(id)).isEmpty()) {
            throw ApiException.notFound("RENTAL_RETURN_NOT_FOUND", "No rental return " + id + " in progress");
        }
        return h;
    }
}
