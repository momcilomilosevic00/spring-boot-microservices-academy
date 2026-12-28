package com.academy.order;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "app.idempotency.cleanup-delay=PT1H")
class OrderHttpTest extends DatabaseTestSupport {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    HttpClient client;

    @BeforeEach void reset() {
        jdbc.update("delete from idempotency_keys");
        jdbc.update("delete from order_items");
        jdbc.update("delete from orders");
        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }
    @AfterEach void close() { client.shutdownNow(); }

    private HttpRequest post(String path, String key, String json) {
        var request = HttpRequest.newBuilder(uri(path))
            .timeout(Duration.ofSeconds(45))
            .header("Content-Type", "application/json");
        if (key != null) request.header("Idempotency-Key", key);
        return request.POST(HttpRequest.BodyPublishers.ofString(json)).build();
    }
    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + "/api/orders" + path);
    }
    private static String body(int q) {
        return """
            {"items":[{"product":"Laptop","quantity":%d}]}
            """.formatted(q);
    }
    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
    private long id(HttpResponse<String> response) {
        assertEquals(201, response.statusCode(), response.body());
        String location = response.headers().firstValue("Location").orElseThrow();
        assertTrue(location.startsWith("/api/orders/"), location);
        return Long.parseLong(location.substring("/api/orders/".length()));
    }
    private long count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }
    private int quantity(long id) {
        return jdbc.queryForObject(
            "select quantity from order_items where order_id=? and product='Laptop'",
            Integer.class, id);
    }
    private List<HttpResponse<String>> twenty(HttpRequest request) throws Exception {
        var futures = IntStream.range(0, 20).mapToObj(i ->
            client.sendAsync(request, HttpResponse.BodyHandlers.ofString())).toList();
        try {
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                .get(60, TimeUnit.SECONDS);
            return futures.stream().map(CompletableFuture::join).toList();
        } finally {
            futures.forEach(f -> { if (!f.isDone()) f.cancel(true); });
        }
    }
    @Test void emptyGet() throws Exception {
        var response = send(HttpRequest.newBuilder(uri("")).GET().build());
        assertEquals(200, response.statusCode());
        assertEquals("[]", response.body().strip());
    }
    @Test void createReplayConflictAndGet() throws Exception {
        var created = send(post("", "key", body(2)));
        long id = id(created);
        assertEquals(id, id(send(post("", "key", body(2)))));
        assertEquals(409, send(post("", "key", body(3))).statusCode());
        assertEquals(1, count("orders"));
        assertEquals(1, count("order_items"));
        assertEquals(1, count("idempotency_keys"));
        assertEquals(2, quantity(id));
        assertEquals(id, jdbc.queryForObject(
            "select order_id from idempotency_keys where request_key='key'", Long.class));
        var get = send(HttpRequest.newBuilder(uri("/" + id)).GET().build());
        assertEquals(200, get.statusCode());
        assertEquals(created.body(), get.body());
    }
    @Test void twentySameKeyCreatesOneOrder() throws Exception {
        var responses = twenty(post("", "race", body(2)));
        assertEquals(20, responses.size());
        var ids = responses.stream().map(this::id).distinct().toList();
        assertEquals(1, ids.size());
        assertEquals(1, count("orders"));
        assertEquals(1, count("order_items"));
        assertEquals(1, count("idempotency_keys"));
        assertEquals(2, quantity(ids.getFirst()));
        System.out.println("20 HTTP creates; 1 committed order");
    }
    @Test void twentyAddsUseParentLock() throws Exception {
        long id = id(send(post("", "add-base", body(2))));
        assertEquals(0L, jdbc.queryForObject(
            "select version from orders where id=?", Long.class, id));
        var responses = twenty(post("/" + id + "/items", null,
            "{\"product\":\"Laptop\",\"quantity\":1}"));
        assertEquals(20, responses.size());
        responses.forEach(r -> assertEquals(200, r.statusCode(), r.body()));
        assertEquals(22, quantity(id));
        assertEquals(20L, jdbc.queryForObject(
            "select version from orders where id=?", Long.class, id));
        assertEquals(1, count("order_items"));
        System.out.println("20 HTTP adds; quantity=22, version=20");
    }
}
