package com.newera.pos;

import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;

/**
 * Start of the POS: a small local web server (AD-02, AD-03). The screens are served from
 * src/main/resources/public and call the system API of ui.api.
 * TODO (W13): create the adapters (stub or real, from the configuration, AD-04), the repositories,
 * the handlers and the controllers, and add the routes of each controller.
 */
public class PosApplication {

    public static final int PORT = 7070;

    public static void main(String[] args) {
        Javalin app = Javalin.create(config -> config.staticFiles.add("/public", Location.CLASSPATH));
        app.get("/api/health", ctx -> ctx.result("OK"));
        app.start(PORT);
    }
}
