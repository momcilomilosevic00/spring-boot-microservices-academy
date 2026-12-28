package com.academy.order;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

class AggregateHttpTest {
    private ConfigurableApplicationContext context;
    private HttpClient client;
    private String base;
    private JdbcTemplate jdbc;
    private static final String BODY = """
        {"items":[{"product":"Laptop","quantity":2},
                  {"product":"Monitor","quantity":3}]}
        """;

    @BeforeEach
    void start() {
        context = new SpringApplicationBuilder(OrderServiceApplication.class)
            .run("--server.port=0");
        int port = ((WebServerApplicationContext) context).getWebServer().getPort();
        base = "http://localhost:" + port + "/api/orders";
        client = HttpClient.newHttpClient();
        jdbc = context.getBean(JdbcTemplate.class);
    }

    @AfterEach
    void stop() {
        if (client != null) client.close();
        if (context != null) context.close();
    }

    private HttpRequest request(String method, String path, String key, String body) {
        var b = HttpRequest.newBuilder(URI.create(base + path))
            .timeout(java.time.Duration.ofSeconds(20));
        if (key != null) b.header("Idempotency-Key", key);
        if (body != null) b.header("Content-Type", "application/json");
        return b.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(body)).build();
    }
    private HttpResponse<String> send(String method, String path, String key, String body)
            throws Exception {
        return client.send(request(method, path, key, body), HttpResponse.BodyHandlers.ofString());
    }
    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
    private int id(HttpResponse<String> r) { return JsonPath.read(r.body(), "$.id"); }
    private int item(HttpResponse<String> r, int index) {
        return JsonPath.read(r.body(), "$.items[" + index + "].id");
    }
    private int quantity(HttpResponse<String> r) {
        return JsonPath.read(r.body(), "$.items[0].quantity");
    }

    @Test
    void createReplayAndConflictAndDelete() throws Exception {
        var a = send("POST", "", "K", BODY);
        assertEquals(201, a.statusCode(), a.body());
        var replay = send("POST", "", "K", BODY);
        assertEquals(201, replay.statusCode());
        assertEquals(a.body(), replay.body());
        assertEquals(a.headers().firstValue("Location"), replay.headers().firstValue("Location"));
        assertEquals(409, send("POST", "", "K", BODY.replace("2", "4")).statusCode());
        assertEquals(1, count("orders"));
        assertEquals(2, count("order_items"));
        String path = "/" + id(a);
        assertEquals(200, send("PATCH", path + "/items/" + item(a, 0), null,
            "{\"quantity\":5}").statusCode());
        assertEquals(5, quantity(send("POST", "", "K", BODY)));
        assertEquals(204, send("DELETE", path, null, null).statusCode());
        assertEquals(409, send("POST", "", "K", BODY).statusCode());
        assertEquals(0, count("orders"));
        assertEquals(0, count("order_items"));
    }

    @Test
    void replaceAddPatchRemove() throws Exception {
        var a = send("POST", "", "K", BODY);
        assertEquals(201, a.statusCode());
        String path = "/" + id(a);
        int laptop = item(a, 0);
        int monitor = item(a, 1);
        var replacement = send("PUT", path, null, """
            {"items":[{"product":"Laptop","quantity":10},
                      {"product":"Mouse","quantity":2}]}
            """);
        assertEquals(200, replacement.statusCode(), replacement.body());
        assertEquals(laptop, item(replacement, 0));
        assertNotEquals(monitor, item(replacement, 1));
        assertEquals(10, quantity(replacement));
        var add = send("POST", path + "/items", null,
            "{\"product\":\"Laptop\",\"quantity\":3}");
        assertEquals(13, quantity(add));
        assertEquals(2, count("order_items"));
        int mouse = item(replacement, 1);
        assertEquals(204, send("DELETE", path + "/items/" + mouse, null, null).statusCode());
        assertEquals(404, send("PATCH", path + "/items/" + mouse, null,
            "{\"quantity\":1}").statusCode());
        assertEquals(409, send("DELETE", path + "/items/" + laptop, null, null).statusCode());
        assertEquals(1, count("order_items"));
        assertEquals(200, send("GET", "", null, null).statusCode());
    }

    @Test
    void invalidInputsAndDistinctIntent() throws Exception {
        var missing = send("POST", "", null, BODY);
        assertEquals(400, missing.statusCode());
        var combined = send("POST", "", "", """
            {"items":[{"product":"","quantity":0}]}
            """);
        assertEquals(400, combined.statusCode(), combined.body());
        Map<String, Object> errors = JsonPath.read(combined.body(), "$.errors");
        assertTrue(errors.containsKey("items[0].product"), combined.body());
        assertTrue(errors.containsKey("items[0].quantity"), combined.body());
        assertTrue(errors.containsKey("idempotencyKey"), combined.body());
        assertEquals(400, send("POST", "", "K", "{\"items\":[]}").statusCode());
        assertEquals(400, send("POST", "", "K", "{\"items\":[null]}").statusCode());
        assertEquals(400, send("POST", "", "K", "{").statusCode());
        assertEquals(0, count("orders"));
        var a = send("POST", "", "A", BODY);
        var b = send("POST", "", "B", BODY);
        assertEquals(201, a.statusCode());
        assertEquals(201, b.statusCode());
        assertNotEquals(id(a), id(b));
        assertEquals(2, count("orders"));
    }

    @Test
    void twentyEqualConcurrentRequests() {
        var req = request("POST", "", "RACE", BODY);
        var futures = IntStream.range(0, 20)
            .mapToObj(i -> client.sendAsync(req, HttpResponse.BodyHandlers.ofString())).toList();
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
            .orTimeout(45, TimeUnit.SECONDS).join();
        var responses = futures.stream().map(CompletableFuture::join).toList();
        assertTrue(responses.stream().allMatch(r -> r.statusCode() == 201));
        assertEquals(1L, responses.stream().map(HttpResponse::body).distinct().count());
        assertEquals(1, count("orders"));
        assertEquals(2, count("order_items"));
    }
}
