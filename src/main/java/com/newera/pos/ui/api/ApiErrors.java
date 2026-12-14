package com.newera.pos.ui.api;

import com.newera.pos.application.NotApprovedException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The error answers of every controller (system_interfaces.md §2, "Errors"): the body is always
 * {@code {"error": "<code>", "message": "<text for the cashier>"}}.
 * The handlers throw IllegalStateException for a request that is not allowed in the current state (409) and
 * IllegalArgumentException for a wrong value (400), NotApprovedException for a store manager who is not approved (403); a method that is still TODO answers 501.
 */
public final class ApiErrors {

    private ApiErrors() {
    }

    /** Adds the exception handlers to the application; called once by PosApplication. */
    public static void addTo(Javalin app) {
        app.exception(ApiException.class, (e, ctx) -> answer(ctx, e.status(), e.code(), e.getMessage()));
        app.exception(NotApprovedException.class, (e, ctx) -> answer(ctx, 403, "NOT_APPROVED", e.getMessage()));
        app.exception(IllegalStateException.class, (e, ctx) -> answer(ctx, 409, "NOT_ALLOWED", e.getMessage()));
        app.exception(IllegalArgumentException.class, (e, ctx) -> answer(ctx, 400, "INVALID_INPUT", e.getMessage()));
        app.exception(UnsupportedOperationException.class,
                (e, ctx) -> answer(ctx, 501, "NOT_IMPLEMENTED", e.getMessage()));
    }

    static void answer(Context ctx, int status, String code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", code);
        body.put("message", message);
        ctx.status(status).json(body);
    }
}
