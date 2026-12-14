package com.newera.pos.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.newera.pos.application.CatalogImportResult;
import com.newera.pos.application.ManagerHandler;
import com.newera.pos.application.ReviewResult;
import com.newera.pos.application.interfaces.Page;
import com.newera.pos.application.interfaces.StoreResult;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.InvalidPathException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ManagerController: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * One method for each operation of its handler (system_interfaces.md §3): it checks the format of the
 * request, calls the handler and turns the result into the HTTP answer; no business logic (AD-01).
 * The store manager functions (§3.6): every request carries {@code "manager": {"employeeID", "pin"}} in its body, also the
 * lists (they are sent with POST because the PIN is never put in a URL, AD-09). A manager who is not approved is a 403
 * ({@code NotApprovedException}, turned into the answer by {@link ApiErrors}). The PIN is never logged or returned.
 */
public class ManagerController {

    private static final int DEFAULT_LIMIT = 20;

    private final ManagerHandler handler;

    public ManagerController(ManagerHandler handler) {
        this.handler = handler;
    }

    /** Adds the routes of this controller (system_interfaces.md §3.6). */
    public void addRoutes(Javalin app) {
        app.post("/api/manager/flagged-products", this::listFlaggedProducts);
        app.post("/api/manager/rental-conflicts", this::listRentalConflicts);
        app.post("/api/manager/rental-conflicts/{conflictID}/resolve", this::resolveRentalConflict);
        app.post("/api/manager/accounting-queue/{transactionID}/resend", this::resendAccountingRecord);
        app.post("/api/manager/accounting-queue", this::getAccountingQueueStatus);
        app.post("/api/manager/holds", this::listHolds);
        app.post("/api/manager/holds/{serialNumber}/removal", this::removeHold);
        app.put("/api/settings/default-tax-rate", this::changeDefaultTaxRate);
        app.put("/api/employees/{employeeID}/local-status", this::setEmployeeLocalStatus);
        app.post("/api/manager/sessions-to-review", this::listSessionsToReview);
        app.post("/api/sessions/{sessionID}/review", this::confirmSessionReview);
        app.post("/api/catalog/imports", this::importCatalog);
    }

    /** FR-68: the products below the reorder threshold and the products to check; the stock check may be missing (stockCheckAvailable false). */
    void listFlaggedProducts(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        ApiJson.Manager m = ApiJson.manager(body);
        ctx.json(handler.listFlaggedProducts(m.employeeID(), m.pin(), limit(body), offset(body)));
    }

    /** AD-05: the unresolved conflicts; 409 when the store database is not available. */
    void listRentalConflicts(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        ApiJson.Manager m = ApiJson.manager(body);
        answerPage(ctx, handler.listRentalConflicts(m.employeeID(), m.pin(), limit(body), offset(body)));
    }

    /** AD-05, QA-16: 409 when there is no unresolved conflict with this ID or the store database is not available. */
    void resolveRentalConflict(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        String conflictID = ctx.pathParam("conflictID");
        String reason = ApiJson.text(body, "reason");
        ApiJson.Manager m = ApiJson.manager(body);
        StoreResult result = handler.resolveRentalConflict(conflictID, m.employeeID(), m.pin(), reason);
        switch (result) {
            case OK -> ctx.json(Map.of("conflictID", conflictID, "resolved", true));
            case NOT_TO_REVIEW -> throw ApiException.conflict("CONFLICT_NOT_OPEN",
                    "There is no unresolved conflict " + conflictID);
            case NOT_AVAILABLE -> throw storeNotAvailable();
        }
    }

    /** AD-06: 409 when the record is not the refused first record of the queue. */
    void resendAccountingRecord(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        String transactionID = ctx.pathParam("transactionID");
        String reason = ApiJson.text(body, "reason");
        ApiJson.Manager m = ApiJson.manager(body);
        handler.resendAccountingRecord(transactionID, m.employeeID(), m.pin(), reason);
        ctx.json(Map.of("transactionID", transactionID, "status", "WAITING"));
    }

    /** FR-76: number of records waiting, age of the oldest, and the refused first record with its reason. */
    void getAccountingQueueStatus(Context ctx) {
        ApiJson.Manager m = ApiJson.manager(ApiJson.body(ctx));
        ctx.json(handler.getAccountingQueueStatus(m.employeeID(), m.pin()));
    }

    /** AD-05: the items on hold in the store database; 409 when it is not available. */
    void listHolds(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        ApiJson.Manager m = ApiJson.manager(body);
        answerPage(ctx, handler.listHolds(m.employeeID(), m.pin(), limit(body), offset(body)));
    }

    /** AD-05: 404 the item has no hold; 409 the item is rented or the store database is not available. */
    void removeHold(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        String serialNumber = ctx.pathParam("serialNumber");
        String reason = ApiJson.text(body, "reason");
        ApiJson.Manager m = ApiJson.manager(body);
        StoreResult result = handler.removeHold(serialNumber, m.employeeID(), m.pin(), reason);
        switch (result) {
            case OK -> ctx.json(Map.of("serialNumber", serialNumber, "removed", true));
            case NOT_TO_REVIEW -> throw ApiException.notFound("HOLD_NOT_FOUND", "The item " + serialNumber + " has no hold");
            case NOT_AVAILABLE -> throw storeNotAvailable();
        }
    }

    /** FR-69: 400 a rate that is not between 0 and 1; 409 the store database is not available. */
    void changeDefaultTaxRate(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        BigDecimal rate = rate(body);
        ApiJson.Manager m = ApiJson.manager(body);
        StoreResult result = handler.changeDefaultTaxRate(rate, m.employeeID(), m.pin());
        if (result != StoreResult.OK) {
            throw storeNotAvailable();
        }
        ctx.json(Map.of("rate", rate.stripTrailingZeros().toPlainString()));
    }

    /** FR-70: {@code "active": false} disables the employee in the local list, {@code true} removes the mark. */
    void setEmployeeLocalStatus(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        String employeeID = ctx.pathParam("employeeID");
        JsonNode active = body.get("active");
        if (active == null || !active.isBoolean()) {
            throw ApiException.invalid("The field active must be true or false");
        }
        ApiJson.Manager m = ApiJson.manager(body);
        if (active.asBoolean()) {
            handler.enableEmployee(employeeID, m.employeeID(), m.pin());
        } else {
            handler.disableEmployee(employeeID, m.employeeID(), m.pin());
        }
        ctx.json(Map.of("employeeID", employeeID, "active", active.asBoolean()));
    }

    /** FR-74: the sessions with a difference larger than 5.00 that nobody has reviewed; 409 when the store database is not available. */
    void listSessionsToReview(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        ApiJson.Manager m = ApiJson.manager(body);
        answerPage(ctx, handler.listSessionsToReview(m.employeeID(), m.pin(), limit(body), offset(body)));
    }

    /** Contract 29: 404 no session with this ID; 409 it is not waiting for review or the store database is not available. */
    void confirmSessionReview(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        String sessionID = ctx.pathParam("sessionID");
        String reason = ApiJson.optionalText(body, "reason");
        ApiJson.Manager m = ApiJson.manager(body);
        ReviewResult result = handler.confirmSessionReview(sessionID, m.employeeID(), m.pin(), reason);
        switch (result) {
            case OK -> ctx.json(Map.of("sessionID", sessionID, "reviewed", true));
            case INVALID_REASON -> throw ApiException.invalid("The reason is missing");
            case NOT_APPROVED -> throw ApiException.notApproved();
            case STORE_NOT_AVAILABLE -> throw storeNotAvailable();
            case NOT_FOUND -> throw ApiException.notFound("SESSION_NOT_FOUND", "No session " + sessionID);
            case NOT_TO_REVIEW -> throw ApiException.conflict("NOT_TO_REVIEW", "The session is not waiting for a review");
        }
    }

    /** IR-17: the number of products imported, or the problem; the previous catalog is kept unless IMPORTED. */
    void importCatalog(Context ctx) {
        JsonNode body = ApiJson.body(ctx);
        Path file = file(ApiJson.text(body, "file"));
        ApiJson.Manager m = ApiJson.manager(body);
        CatalogImportResult result = handler.importCatalog(file, m.employeeID(), m.pin());
        switch (result.status()) {
            case IMPORTED, NO_NEW_FILE -> ctx.json(result);
            case REJECTED -> throw new ApiException(422, "CATALOG_REJECTED", "The file has missing or invalid fields: "
                    + result.reason());
            case FILE_NOT_AVAILABLE -> throw ApiException.conflict("CATALOG_FILE_NOT_AVAILABLE",
                    "The catalog file cannot be read");
            case STORE_NOT_AVAILABLE -> throw storeNotAvailable();
        }
    }

    // ------------------------------------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------------------------------------

    private static <T> void answerPage(Context ctx, Page<T> page) {
        if (page.status() != Page.Status.OK) {
            throw storeNotAvailable();
        }
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("items", page.items());
        answer.put("hasMore", page.hasMore());
        ctx.json(answer);
    }

    private static ApiException storeNotAvailable() {
        return ApiException.conflict("STORE_NOT_AVAILABLE", "The store database is not available");
    }

    private static int limit(JsonNode body) {
        return body.has("limit") ? ApiJson.wholeNumber(body, "limit") : DEFAULT_LIMIT;
    }

    private static int offset(JsonNode body) {
        return body.has("offset") ? ApiJson.wholeNumber(body, "offset") : 0;
    }

    private static BigDecimal rate(JsonNode body) {
        try {
            return new BigDecimal(ApiJson.text(body, "rate"));
        } catch (NumberFormatException e) {
            throw ApiException.invalid("The field rate is not a number");
        }
    }

    private static Path file(String text) {
        try {
            return Path.of(text);
        } catch (InvalidPathException e) {
            throw ApiException.invalid("The field file is not a valid path");
        }
    }
}
