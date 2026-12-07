package com.newera.pos.ui.api;

import com.newera.pos.application.RentalReturnHandler;
import io.javalin.Javalin;

/**
 * RentalReturnController: design class diagram, diagram 1 of 3 (assets/design_classes_application.puml).
 * One method for each operation of its handler (system_interfaces.md §3): it checks the format of the
 * request, calls the handler and turns the result into the HTTP answer; no business logic (AD-01).
 */
public class RentalReturnController {

    private final RentalReturnHandler handler;

    public RentalReturnController(RentalReturnHandler handler) {
        this.handler = handler;
    }

    /** Adds the routes of this controller (system_interfaces.md §3). */
    public void addRoutes(Javalin app) {
        // TODO: one route for each operation of RentalReturnHandler
    }
}
