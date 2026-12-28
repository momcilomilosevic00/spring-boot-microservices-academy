package com.academy.order;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

class IdempotencyHttpTest {
    private ConfigurableApplicationContext context;
    private HttpClient client;
    private String base;
    private static final String LAPTOP =
        "{\"product\":\"Laptop\",\"quantity\":2}";
    private static final String MONITOR =
        "{\"product\":\"Monitor\",\"quantity\":2}";

    @BeforeEach
    void start() {
        context = new SpringApplicationBuilder(OrderServiceApplication.class)
            .run("--server.port=0");
        int port = ((WebServerApplicationContext) context)
            .getWebServer().getPort();
        base = "http://localhost:" + port;
        client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterEach
    void stop() {
        if (client != null) client.close();
        if (context != null) context.close();
    }

    private HttpRequest request(String method, String path, String key,
            String body) {
        var builder = HttpRequest.newBuilder(URI.create(base + path))
            .timeout(Duration.ofSeconds(15));
        if (body != null) builder.header("Content-Type", "application/json");
        if (key != null) builder.header("Idempotency-Key", key);
        return builder.method(method, body == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private HttpResponse<String> send(String method, String path, String key,
            String body) throws Exception {
        return client.send(request(method, path, key, body),
            HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String key, String body) throws Exception {
        return send("POST", "/api/orders", key, body);
    }

    private void problem(HttpResponse<String> response, int status) {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
            .startsWith("application/problem+json"), response.body());
        assertEquals(status, (Integer) JsonPath.read(response.body(), "$.status"));
    }

    private void field(HttpResponse<String> response, String name) {
        List<?> messages = JsonPath.read(response.body(), "$.errors['" + name + "']");
        assertFalse(messages.isEmpty());
    }

    private int count() throws Exception {
        String body = send("GET", "/api/orders", null, null).body();
        return JsonPath.read(body, "$.length()");
    }

    @Test
    void missingAndBlankKeyAndInvalidBody() throws Exception {
        var missing = post(null, LAPTOP);
        problem(missing, 400);
        field(missing, "idempotencyKey");

        var blank = post("", LAPTOP);
        problem(blank, 400);
        field(blank, "idempotencyKey");

        var longKey = post("X".repeat(129), LAPTOP);
        problem(longKey, 400);
        field(longKey, "idempotencyKey");

        var invalid = post("INVALID", "{\"product\":\"\",\"quantity\":0}");
        problem(invalid, 400);
        field(invalid, "product");
        field(invalid, "quantity");

        var combined = post("", "{\"product\":\"\",\"quantity\":0}");
        problem(combined, 400);
        field(combined, "idempotencyKey");
        field(combined, "product");
        field(combined, "quantity");
        assertEquals(0, count());
        assertEquals(201, post("INVALID", LAPTOP).statusCode());
    }

    @Test
    void malformedJsonMissingResourceAndBodyValidation() throws Exception {
        problem(post("MALFORMED", "{\"product\":"), 400);
        problem(send("GET", "/api/orders/999", null, null), 404);
        problem(send("GET", "/api/orders/abc", null, null), 400);
        var created = post("VALID", LAPTOP);
        String path = created.headers().firstValue("Location").orElseThrow();
        var invalid = send("PUT", path, null, "{\"product\":\"\",\"quantity\":0}");
        problem(invalid, 400);
        field(invalid, "product");
        field(invalid, "quantity");
        assertEquals(1, count());
    }

    @Test
    void replayAndConflictAndDistinctKeys() throws Exception {
        var a = post("ABC-123", LAPTOP);
        var b = post("ABC-123", "{\"quantity\":2,\"product\":\"Laptop\"}");
        assertEquals(201, a.statusCode());
        assertEquals(201, b.statusCode());
        assertEquals(a.headers().firstValue("Location"), b.headers().firstValue("Location"));
        assertEquals(a.body(), b.body());
        problem(post("ABC-123", MONITOR), 409);
        assertEquals(1, count());
        assertEquals("Laptop", (String) JsonPath.read(
            send("GET", a.headers().firstValue("Location").orElseThrow(),
                null, null).body(), "$.product"));
        var distinct = post("ABC-124", LAPTOP);
        assertEquals(201, distinct.statusCode());
        assertNotEquals(a.headers().firstValue("Location"),
            distinct.headers().firstValue("Location"));
        assertEquals(2, count());
    }

    @Test
    void replayReturnsCurrentStateAndConflictAfterDelete() throws Exception {
        var a = post("REPLAY", LAPTOP);
        String path = a.headers().firstValue("Location").orElseThrow();
        assertEquals(200, send("PATCH", path, null, "{\"quantity\":5}").statusCode());
        var replay = post("REPLAY", LAPTOP);
        assertEquals(201, replay.statusCode());
        assertEquals(5, (Integer) JsonPath.read(replay.body(), "$.quantity"));
        problem(post("REPLAY", "{\"product\":\"Laptop\",\"quantity\":5}"), 409);
        assertEquals(204, send("DELETE", path, null, null).statusCode());
        problem(post("REPLAY", LAPTOP), 409);
        assertEquals(0, count());
    }

    @Test
    void twentyConcurrentRequestsProduceOneOrder() throws Exception {
        var req = request("POST", "/api/orders", "CONCURRENT-001", LAPTOP);
        var futures = IntStream.range(0, 20)
            .mapToObj(i -> client.sendAsync(req, HttpResponse.BodyHandlers.ofString()))
            .toList();
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
            .orTimeout(30, TimeUnit.SECONDS).join();
        var responses = futures.stream().map(CompletableFuture::join).toList();
        assertEquals(Set.of(201), responses.stream().map(HttpResponse::statusCode)
            .collect(Collectors.toSet()));
        assertEquals(1, responses.stream().map(r -> r.headers()
            .firstValue("Location").orElseThrow()).distinct().count());
        assertEquals(1, responses.stream().map(HttpResponse::body).distinct().count());
        assertEquals(1, count());
    }

    @Test
    void competingDifferentPayloadsOneWins() throws Exception {
        var a = client.sendAsync(request("POST", "/api/orders", "RACE", LAPTOP),
            HttpResponse.BodyHandlers.ofString());
        var b = client.sendAsync(request("POST", "/api/orders", "RACE", MONITOR),
            HttpResponse.BodyHandlers.ofString());
        CompletableFuture.allOf(a, b).orTimeout(30, TimeUnit.SECONDS).join();
        assertEquals(Set.of(201, 409), Set.of(a.join().statusCode(), b.join().statusCode()));
        String winner = a.join().statusCode() == 201 ? LAPTOP : MONITOR;
        assertEquals(201, post("RACE", winner).statusCode());
        assertEquals(1, count());
    }
}
