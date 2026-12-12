package com.newera.pos.ui.api;

import com.newera.pos.application.RentalHandler;
import com.newera.pos.application.interfaces.CustomerResult;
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
    }

    /** Contract 10: 201 with the rental ID; 409 when a rental is still open. */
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

    /** The handler, when the rental of the path is the rental in progress; otherwise 404. */
    private RentalHandler rentalOf(Context ctx) {
        RentalHandler h = handler.get();
        String rentalID = ctx.pathParam("rentalID");
        if (h.currentRental().filter(r -> r.transactionID().equals(rentalID)).isEmpty()) {
            throw ApiException.notFound("RENTAL_NOT_FOUND", "No rental " + rentalID + " in progress");
        }
        return h;
    }
}
