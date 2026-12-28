package com.academy.order;

import com.academy.order.observability.OrderCreated;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "app.idempotency.cleanup-delay=PT1H")
class ObservabilityHttpTest extends DatabaseTestSupport {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired MeterRegistry meters;
    @Autowired ApplicationEventPublisher events;
    @Autowired PlatformTransactionManager transactions;
    HttpClient client;

    @BeforeEach void reset() {
        jdbc.update("delete from idempotency_keys");
        jdbc.update("delete from order_items");
        jdbc.update("delete from orders");
        client = HttpClient.newHttpClient();
    }
    @AfterEach void close() { client.shutdownNow(); }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path))
            .timeout(Duration.ofSeconds(20)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> post(String key, int qty) throws Exception {
        return client.send(HttpRequest.newBuilder(uri("/api/orders"))
            .timeout(Duration.ofSeconds(20))
            .header("Content-Type", "application/json")
            .header("Idempotency-Key", key)
            .header("X-Correlation-ID", "lab-" + key)
            .POST(HttpRequest.BodyPublishers.ofString(
                "{\"items\":[{\"product\":\"Laptop\",\"quantity\":" + qty + "}]}"))
            .build(), HttpResponse.BodyHandlers.ofString());
    }
    private double count() {
        return meters.counter("orders.created").count();
    }

    @Test void healthAndHttpMetrics() throws Exception {
        assertEquals(200, get("/actuator/health").statusCode());
        assertEquals(200, get("/livez").statusCode());
        assertEquals(200, get("/readyz").statusCode());
        assertEquals(404, get("/actuator/env").statusCode());
        var response = get("/api/orders/hello");
        assertEquals(200, response.statusCode());
        UUID.fromString(response.headers().firstValue("X-Correlation-ID").orElseThrow());
        var metric = get("/actuator/metrics/http.server.requests");
        assertEquals(200, metric.statusCode());
        assertTrue(metric.body().contains("TOTAL_TIME"), metric.body());
        assertTrue(metric.body().contains("COUNT"), metric.body());
        System.out.println("HTTP metric sample: " + metric.body());
    }

    @Test void newOrdersNotReplaysOrConflicts() throws Exception {
        double baseline = count();
        var first = post("a", 2);
        assertEquals(201, first.statusCode());
        assertEquals("lab-a", first.headers().firstValue("X-Correlation-ID").orElseThrow());
        assertEquals(baseline + 1, count());
        for (int i = 0; i < 5; i++) {
            var replay = post("a", 2);
            assertEquals(201, replay.statusCode());
            assertEquals(first.headers().firstValue("Location"),
                replay.headers().firstValue("Location"));
        }
        assertEquals(409, post("a", 3).statusCode());
        assertEquals(baseline + 1, count());
        assertEquals(201, post("b", 2).statusCode());
        assertEquals(baseline + 2, count());
        assertEquals(2L, jdbc.queryForObject("select count(*) from orders", Long.class));
        assertEquals(200, get("/actuator/metrics/orders.created").statusCode());
        System.out.println("New +1, five replays +0, conflict +0, new key +1");
    }

    @Test void rollbackAndNoTransactionDoNotIncrement() {
        double baseline = count();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            events.publishEvent(new OrderCreated(123));
            assertEquals(baseline, count());
            status.setRollbackOnly();
        });
        events.publishEvent(new OrderCreated(123));
        assertEquals(baseline, count());
    }
}
