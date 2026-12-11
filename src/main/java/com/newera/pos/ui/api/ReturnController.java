package com.newera.pos.ui.api;

import com.newera.pos.application.ReturnHandler;
import io.javalin.Javalin;
import java.util.function.Supplier;

/**
 * ReturnController: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * One method for each operation of its handler (system_interfaces.md §3): it checks the format of the
 * request, calls the handler and turns the result into the HTTP answer; no business logic (AD-01).
 * The handler belongs to the open cashier session, so the controller gets it from a supplier (PosApplication):
 * call {@code handler.get()} in each route; without an open session it answers 409.
 */
public class ReturnController {

    private final Supplier<ReturnHandler> handler;

    public ReturnController(Supplier<ReturnHandler> handler) {
        this.handler = handler;
    }

    /** Adds the routes of this controller (system_interfaces.md §3). */
    public void addRoutes(Javalin app) {
        // TODO: one route for each operation of ReturnHandler
    }
}
