package com.newera.pos.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.newera.pos.application.RentalHandler;
import com.newera.pos.application.RentalLineResult;
import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.domain.transactions.RentalTotals;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.Map;
import java.util.function.Supplier;

/**
 * RentalController: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * One method for each operation of its handler (system_interfaces.md §3): it checks the format of the
 * request, calls the handler and turns the result into the HTTP answer; no business logic (AD-01).
 * The handler belongs to the open cashier session, so the controller gets it from a supplier (PosApplication);
 * without an open session the supplier answers 409.
 */
public class RentalController {

    private final Supplier<RentalHandler> handler;

    public RentalController(Supplier<RentalHandler> handler) {
        this.handler = handler;
    }

    /** Adds the routes of this controller (system_interfaces.md §3.4). */
    public void addRoutes(Javalin app) {
        app.post("/api/rentals", this::makeNewRental);
        app.put("/api/rentals/{rentalID}/customer", this::enterCustomerID);
        app.post("/api/rentals/{rentalID}/customer", this::registerCustomer);
        app.post("/api/rentals/{rentalID}/lines", this::enterRentalItem);
        app.put("/api/rentals/{rentalID}/lines/{lineNumber}/period", this::selectRentalPeriod);
        app.post("/api/rentals/{rentalID}/end", this::endRental);
        app.post("/api/rentals/{rentalID}/payment", this::makePayment);
        app.delete("/api/rentals/{rentalID}", this::cancelRental);
    }

    /** Contract 10: 201 with the rental ID; a rental that was not paid is cancelled. */
    void makeNewRental(Context ctx) {
        String rentalID = handler.get().makeNewRental();
        ctx.status(201).json(Map.of("rentalID", rentalID));
    }

    /** Contract 11: the customer is accepted; 404 unknown customer (4a); 409 overdue rental (BR-12). */
    void enterCustomerID(Context ctx) {
        RentalHandler h = rentalOf(ctx);
        String customerID = ApiJson.text(ApiJson.body(ctx), "customerID");
        CustomerResult result = h.enterCustomerID(customerID);
        switch (result.status()) {
            case NOT_FOUND, NOT_AVAILABLE -> throw ApiException.notFound("UNKNOWN_CUSTOMER", "Unknown customer " + customerID);
            case OVERDUE -> throw ApiException.conflict("OVERDUE_RENTAL",
                    "The customer " + customerID + " has an overdue rental and cannot rent");
            default -> ctx.json(Map.of("customerID", result.customer().getCustomerID()));
        }
    }

    /** Contract 12 (4a.3): 201 with the new customer ID, linked to the rental; no other personal data (DR-18). */
    void registerCustomer(Context ctx) {
        String customerID = rentalOf(ctx).registerCustomer();
        ctx.status(201).json(Map.of("customerID", customerID));
    }

    /**
     * Contract 13: description, item status, fee per day and deposit of the new line.
     * 404 unknown serial number; 409 item not Available (BR-11), held by another register or already in the rental.
     */
    void enterRentalItem(Context ctx) {
        RentalHandler h = rentalOf(ctx);
        String serialNumber = ApiJson.text(ApiJson.body(ctx), "serialNumber");
        RentalLineResult line = h.enterRentalItem(serialNumber);
        switch (line.status()) {
            case UNKNOWN_ITEM -> throw ApiException.notFound("UNKNOWN_ITEM", "Unknown serial number " + serialNumber);
            case ALREADY_IN_RENTAL -> throw ApiException.conflict("ALREADY_IN_RENTAL",
                    "The item " + serialNumber + " is already in this rental");
            case ITEM_NOT_AVAILABLE -> throw ApiException.conflict("ITEM_NOT_AVAILABLE", "The item " + serialNumber
                    + " cannot be rented" + (line.itemStatus() == null ? "" : ": " + line.itemStatus()));
            default -> ctx.json(line);
        }
    }

    /** Contract 14: rental fee, due date and deposit of the line; 400 for a period that is not 1, 3 or 7 days (BR-15). */
    void selectRentalPeriod(Context ctx) {
        RentalHandler h = rentalOf(ctx);
        int days = ApiJson.wholeNumber(ApiJson.body(ctx), "days");
        RentalLineResult line = h.selectRentalPeriod(lineNumber(ctx), days);
        if (line.status() == RentalLineResult.Status.INVALID_PERIOD) {
            throw ApiException.invalid("The rental period must be 1, 3 or 7 days, for a line of this rental");
        }
        ctx.json(line);
    }

    /**
     * Contract 15: rental fee, tax, deposit (not taxed, BR-10) and total; {@code "taxToBeCorrected": true} when the
     * default tax rate was used (IR-05). 409 when the rental has no lines or a line has no period.
     */
    void endRental(Context ctx) {
        RentalTotals totals = rentalOf(ctx).endRental();
        ctx.json(totals);
    }

    /** Contract 4 for a rental: the same body and answer as for a sale; after APPROVED the items are Rented. */
    void makePayment(Context ctx) {
        RentalHandler h = rentalOf(ctx);
        JsonNode body = ApiJson.body(ctx);
        ctx.json(PaymentAnswer.of(h.makePayment(ApiJson.money(body, "amount"),
                PaymentAnswer.tender(ApiJson.text(body, "tenderType")))));
    }

    /** Cancels the rental (FR-36): 204, the holds are removed and the item status does not change; 409 when paid. */
    void cancelRental(Context ctx) {
        rentalOf(ctx).cancelRental();
        ctx.status(204);
    }

    /** The handler, when the rental of the path is the rental in progress; otherwise 404. */
    private RentalHandler rentalOf(Context ctx) {
        RentalHandler h = handler.get();
        String rentalID = ctx.pathParam("rentalID");
        if (h.currentRental().filter(r -> r.transactionID().equals(rentalID)).isEmpty()) {
            throw ApiException.notFound("RENTAL_NOT_FOUND", "No rental " + rentalID + " in progress");
        }
        return h;
    }

    private static int lineNumber(Context ctx) {
        try {
            return Integer.parseInt(ctx.pathParam("lineNumber"));
        } catch (NumberFormatException e) {
            throw ApiException.invalid("The line number must be a whole number");
        }
    }
}
