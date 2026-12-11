package com.newera.pos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.StartUpResult;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test of the wiring of PosApplication: the POS starts with an empty local database, the start-up answers OK, the
 * screens and /api/health are served, and a request without an open cashier session is refused with the JSON error
 * of system_interfaces.md §2. The store database is not there, so the POS goes on with its local copy (AD-05).
 */
class PosApplicationTest {

    @TempDir
    static Path folder;

    static PosApplication pos;
    static final HttpClient CLIENT = HttpClient.newHttpClient();

    @BeforeAll
    static void start() {
        System.setProperty("pos.localDatabase", folder.resolve("pos-test.db").toString());
        System.setProperty("pos.storeDatabase.url", "jdbc:postgresql://127.0.0.1:1/none");
        pos = PosApplication.start(0);
    }

    @AfterAll
    static void stop() {
        pos.stop();
        System.clearProperty("pos.localDatabase");
        System.clearProperty("pos.storeDatabase.url");
    }

    static HttpResponse<String> send(String method, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + pos.port() + path))
                .method(method, HttpRequest.BodyPublishers.noBody()).build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void startsAndAnswers() throws Exception {
        assertEquals(StartUpResult.Status.OK, pos.startUpResult().status());
        assertEquals("R01", pos.startUpResult().registerID());
        HttpResponse<String> health = send("GET", "/api/health");
        assertEquals(200, health.statusCode());
        assertEquals("OK", health.body());
        assertEquals(200, send("GET", "/index.html").statusCode());
    }

    @Test
    void noSessionIsAConflict() throws Exception {
        HttpResponse<String> sale = send("POST", "/api/sales");
        assertEquals(409, sale.statusCode());
        assertTrue(sale.body().contains("\"error\":\"NOT_ALLOWED\""), sale.body());
        assertTrue(sale.body().contains("no open cashier session"), sale.body());
        assertEquals(409, send("POST", "/api/rental-returns").statusCode());
    }
}
