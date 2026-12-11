package com.newera.pos.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.newera.pos.application.LineResult;
import com.newera.pos.application.SaleHandler;
import com.newera.pos.application.TotalResult;
import com.newera.pos.domain.shared.Money;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.Map;
import java.util.function.Supplier;

/**
 * SaleController: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * One method for each operation of its handler (system_interfaces.md §3): it checks the format of the
 * request, calls the handler and turns the result into the HTTP answer; no business logic (AD-01).
 * The handler belongs to the open cashier session, so the controller gets it from a supplier (PosApplication);
 * without an open session the supplier answers 409.
 */
public class SaleController {

    private final Supplier<SaleHandler> handler;

    public SaleController(Supplier<SaleHandler> handler) {
        this.handler = handler;
    }

    /** Adds the routes of this controller (system_interfaces.md §3.2). */
    public void addRoutes(Javalin app) {
        app.post("/api/sales", this::makeNewSale);
        app.post("/api/sales/{saleID}/lines", this::enterItem);
        app.delete("/api/sales/{saleID}/lines/{lineNumber}", this::removeItem);
        app.put("/api/sales/{saleID}/lines/{lineNumber}/price", this::overridePrice);
        app.post("/api/sales/{saleID}/end", this::endSale);
        app.post("/api/sales/{saleID}/payment", this::makePayment);
        app.delete("/api/sales/{saleID}", this::cancelSale);
        app.get("/api/tenders", this::getAvailableTenders);
    }

    /** Contract 1: 201 with the sale ID. */
    void makeNewSale(Context ctx) {
        String saleID = handler.get().makeNewSale();
        ctx.status(201).json(Map.of("saleID", saleID));
    }

    /** Contract 2: 404 unknown item (4a), 400 quantity not valid; a warning when the stock goes below zero. */
    void enterItem(Context ctx) {
        SaleHandler h = saleOf(ctx);
        JsonNode body = ApiJson.body(ctx);
        String itemID = ApiJson.text(body, "itemID");
        int quantity = body.has("quantity") ? ApiJson.wholeNumber(body, "quantity") : 1;
        if (quantity <= 0) {
            throw ApiException.invalid("The quantity must be a whole number larger than 0");
        }
        LineResult line = h.enterItem(itemID, quantity);
        if (line.status() == LineResult.Status.UNKNOWN_ITEM) {
            throw ApiException.notFound("UNKNOWN_ITEM", "Unknown item " + itemID);
        }
        ctx.json(line);
    }

    /** Contract 32: the new running subtotal. */
    void removeItem(Context ctx) {
        SaleHandler h = saleOf(ctx);
        Money subtotal = h.removeItem(lineNumber(ctx));
        ctx.json(Map.of("subtotal", subtotal));
    }

    /** Contract 31: 403 when the store manager is not approved (BR-04). */
    void overridePrice(Context ctx) {
        SaleHandler h = saleOf(ctx);
        JsonNode body = ApiJson.body(ctx);
        Money newPrice = ApiJson.money(body, "newPrice");
        if (newPrice.isNegative()) {
            throw ApiException.invalid("The new price cannot be negative");
        }
        ApiJson.Manager manager = ApiJson.manager(body);
        LineResult line = h.overridePrice(lineNumber(ctx), newPrice, manager.employeeID(), manager.pin());
        if (line.status() == LineResult.Status.NOT_APPROVED) {
            throw ApiException.notApproved();
        }
        ctx.json(line);
    }

    /** Contract 3: subtotal, tax and total; 409 for a sale without lines. */
    void endSale(Context ctx) {
        TotalResult totals = saleOf(ctx).endSale();
        if (totals.status() == TotalResult.Status.NO_LINES) {
            throw ApiException.conflict("NO_LINES", "The sale has no items");
        }
        ctx.json(totals);
    }

    /** Contract 4: APPROVED, DECLINED, NOT_AVAILABLE or CARD_NOT_READ; 409 or 422 when it cannot be paid. */
    void makePayment(Context ctx) {
        SaleHandler h = saleOf(ctx);
        JsonNode body = ApiJson.body(ctx);
        ctx.json(PaymentAnswer.of(h.makePayment(ApiJson.money(body, "amount"),
                PaymentAnswer.tender(ApiJson.text(body, "tenderType")))));
    }

    /** Contract 33: 409 when the sale is already paid. */
    void cancelSale(Context ctx) {
        saleOf(ctx).cancelSale();
        ctx.status(204);
    }

    /** The tenders of the configuration (AD-08), the same for a sale, a rental and a rental return. */
    void getAvailableTenders(Context ctx) {
        ctx.json(handler.get().getAvailableTenders());
    }

    /** The handler, when the sale of the path is the sale in progress; otherwise 404. */
    private SaleHandler saleOf(Context ctx) {
        SaleHandler h = handler.get();
        String saleID = ctx.pathParam("saleID");
        if (h.currentSale().filter(s -> s.transactionID().equals(saleID)).isEmpty()) {
            throw ApiException.notFound("SALE_NOT_FOUND", "No sale " + saleID + " in progress");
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
