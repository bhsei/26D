package com.newera.pos.ui.api;

import com.fasterxml.jackson.databind.JsonNode;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.function.Consumer;

/** A Javalin server on a free port with the JSON and the errors of PosApplication, and a client for the tests. */
final class ApiTestServer implements AutoCloseable {

    /** One answer: the HTTP status and the JSON body. */
    record Answer(int status, JsonNode json) {

        String text(String field) {
            return json.path(field).asText();
        }
    }

    private final Javalin app;
    private final HttpClient client = HttpClient.newHttpClient();

    ApiTestServer(Consumer<Javalin> routes) {
        app = Javalin.create(config -> config.jsonMapper(new JavalinJackson(ApiJson.mapper(), false)));
        ApiErrors.addTo(app);
        routes.accept(app);
        app.start("127.0.0.1", 0);
    }

    Answer send(String method, String path, String json) {
        HttpRequest.BodyPublisher body = json == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + app.port() + path))
                .header("Content-Type", "application/json").method(method, body).build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode node = response.body().isBlank() ? ApiJson.mapper().createObjectNode()
                    : ApiJson.mapper().readTree(response.body());
            return new Answer(response.statusCode(), node);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        app.stop();
    }
}
